#ifdef __APPLE__

#include "vulkan/mailbox_presenter.h"

#include "core/error.h"
#include "core/log.h"
#include "core/prof.h"
#include "core/threads.h"
#include "render/renderer.h"
#include "vulkan/device.h"
#include "vulkan/frame.h"
#include "vulkan/memory.h"

#include <CoreGraphics/CoreGraphics.h>
#include <mach/mach_time.h>
#include <pthread.h>

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdlib>
#include <cstring>

namespace at {
    namespace {
        const mach_timebase_info_data_t &machTimebase() {
            static const mach_timebase_info_data_t info = [] {
                mach_timebase_info_data_t tb{};
                mach_timebase_info(&tb);
                if (tb.numer == 0 || tb.denom == 0) {
                    tb.numer = 1;
                    tb.denom = 1;
                }
                return tb;
            }();
            return info;
        }

        u64 machToNanos(u64 ticks) {
            const auto &tb = machTimebase();
            return static_cast<u64>((static_cast<unsigned __int128>(ticks) * tb.numer) / tb.denom);
        }

        u64 nanosToMach(u64 ns) {
            const auto &tb = machTimebase();
            return static_cast<u64>((static_cast<unsigned __int128>(ns) * tb.denom) / tb.numer);
        }

        double queryMainDisplayRefreshHz() {
            CGDirectDisplayID mainId = CGMainDisplayID();
            CGDisplayModeRef mode = CGDisplayCopyDisplayMode(mainId);
            if (!mode) return 60.0;
            double hz = CGDisplayModeGetRefreshRate(mode);
            CGDisplayModeRelease(mode);
            return (hz >= 24.0 && hz <= 600.0) ? hz : 60.0;
        }

        // FRAMES in-flight renders + 1 latestReadyRing + 1 prevReadyRing + 1 presentInFlightRing + 2 spares = zero hazards.
        u32 ringImageCount() {
            return Renderer::FRAMES + 5;
        }
    } // namespace

    MailboxPresenter::MailboxPresenter(const Device &device, VkSurfaceKHR surface, MemoryAllocator &allocator)
        : device(device), allocator(allocator), swapchain(device, surface) {
        format = swapchain.format;
        layout = VK_IMAGE_LAYOUT_GENERAL;
        blitTarget = true;
        readSource = true;
        nominalHz = queryMainDisplayRefreshHz();

        if (device.presentQueue != device.queue && device.timelineSemaphore && vkWaitSemaphores) {
            VkSemaphoreTypeCreateInfo typeInfo{.sType = VK_STRUCTURE_TYPE_SEMAPHORE_TYPE_CREATE_INFO};
            typeInfo.semaphoreType = VK_SEMAPHORE_TYPE_TIMELINE;
            typeInfo.initialValue = 0;
            VkSemaphoreCreateInfo tlInfo{.sType = VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO};
            tlInfo.pNext = &typeInfo;
            if (vkCreateSemaphore(device.handle, &tlInfo, nullptr, &renderTimeline) == VK_SUCCESS) {
                useDedicatedQueue = true;
            }
        }

        VkCommandPoolCreateInfo poolInfo{.sType = VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO};
        poolInfo.flags = VK_COMMAND_POOL_CREATE_TRANSIENT_BIT | VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT;
        poolInfo.queueFamilyIndex = useDedicatedQueue ? device.presentQueueFamily : device.queueFamily;
        check(vkCreateCommandPool(device.handle, &poolInfo, nullptr, &presentPool), "vkCreateCommandPool");

        VkCommandBufferAllocateInfo cmdInfo{.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO};
        cmdInfo.commandPool = presentPool;
        cmdInfo.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
        cmdInfo.commandBufferCount = 1;
        check(vkAllocateCommandBuffers(device.handle, &cmdInfo, &presentCmd), "vkAllocateCommandBuffers");

        VkFenceCreateInfo fenceInfo{.sType = VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};
        fenceInfo.flags = VK_FENCE_CREATE_SIGNALED_BIT;
        check(vkCreateFence(device.handle, &fenceInfo, nullptr, &presentFence), "vkCreateFence");

        VkSemaphoreCreateInfo semInfo{.sType = VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO};
        check(vkCreateSemaphore(device.handle, &semInfo, nullptr, &swapAcquire), "vkCreateSemaphore");

        vblankSem = dispatch_semaphore_create(0);
    }

    MailboxPresenter::~MailboxPresenter() {
        stopPresentThread();
        if (presentFence) waitFence(device, presentFence, "the last mailbox present");
        destroyRing();
        if (renderTimeline) vkDestroySemaphore(device.handle, renderTimeline, nullptr);
        if (swapAcquire) vkDestroySemaphore(device.handle, swapAcquire, nullptr);
        if (presentFence) vkDestroyFence(device.handle, presentFence, nullptr);
        if (presentPool) vkDestroyCommandPool(device.handle, presentPool, nullptr);
        if (vblankSem) {
            dispatch_release(vblankSem);
            vblankSem = nullptr;
        }
    }

    CVReturn MailboxPresenter::displayLinkCallback(CVDisplayLinkRef,
                                                   const CVTimeStamp *,
                                                   const CVTimeStamp *inOutputTime,
                                                   CVOptionFlags,
                                                   CVOptionFlags *,
                                                   void *context) {
        auto *self = static_cast<MailboxPresenter *>(context);
        if (inOutputTime && (inOutputTime->flags & kCVTimeStampHostTimeValid) && inOutputTime->hostTime > 0) {
            const u64 outHost = inOutputTime->hostTime;
            const u64 prevOut = self->lastOutputHostTime.exchange(outHost, std::memory_order_acq_rel);
            if (prevOut > 0 && outHost > prevOut) {
                const u64 delta = outHost - prevOut;
                const u64 nomPeriod = self->nominalPeriodMach.load(std::memory_order_relaxed);
                if (nomPeriod > 0 && delta >= (nomPeriod * 4) / 5 && delta <= (nomPeriod * 6) / 5) {
                    self->measuredPeriodMach.store(delta, std::memory_order_release);
                }
            }
        }
        if (self->vblankSem && !self->vblankPending.exchange(true, std::memory_order_acq_rel)) {
            dispatch_semaphore_signal(self->vblankSem);
        }
        return kCVReturnSuccess;
    }

    void MailboxPresenter::waitIdle() {
        stopPresentThread();
        if (presentFence) waitFence(device, presentFence, "waiting for mailbox present");
    }

    void MailboxPresenter::startPresentThread() {
        stopPresentThread();
        vblankPending.store(false, std::memory_order_relaxed);
        lastOutputHostTime.store(0, std::memory_order_relaxed);
        measuredPeriodMach.store(0, std::memory_order_relaxed);
        nominalPeriodMach.store(nanosToMach(static_cast<u64>(1e9 / std::max(24.0, nominalHz))),
                                std::memory_order_relaxed);
        if (vblankSem) {
            while (dispatch_semaphore_wait(vblankSem, DISPATCH_TIME_NOW) == 0) {}
        }
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
        if (useImmediateCVLink && vblankSem) {
            CVReturn rc = CVDisplayLinkCreateWithCGDisplay(CGMainDisplayID(), &displayLink);
            if (rc != kCVReturnSuccess || !displayLink) {
                rc = CVDisplayLinkCreateWithActiveCGDisplays(&displayLink);
            }
            if (rc == kCVReturnSuccess && displayLink) {
                CVTime period = CVDisplayLinkGetNominalOutputVideoRefreshPeriod(displayLink);
                if (!(period.flags & kCVTimeIsIndefinite) && period.timeValue > 0 && period.timeScale > 0) {
                    double linkHz = static_cast<double>(period.timeScale) / static_cast<double>(period.timeValue);
                    if (linkHz >= 24.0 && linkHz <= 600.0) {
                        nominalHz = linkHz;
                        nominalPeriodMach.store(nanosToMach(static_cast<u64>(1e9 / nominalHz)),
                                                std::memory_order_relaxed);
                    }
                }
                CVDisplayLinkSetOutputCallback(displayLink, &MailboxPresenter::displayLinkCallback, this);
                if (CVDisplayLinkStart(displayLink) != kCVReturnSuccess) {
                    CVDisplayLinkRelease(displayLink);
                    displayLink = nullptr;
                }
            } else {
                displayLink = nullptr;
            }
        }
#pragma clang diagnostic pop
        {
            std::lock_guard<std::mutex> lock(ringMutex);
            stopRequested = false;
            threadRunning = true;
        }
        presentThread = std::thread([this] {
            pthread_setname_np("astatine-present");
            raiseCurrentThreadPriority();
            presentLoop();
        });
    }

    void MailboxPresenter::stopPresentThread() {
        {
            std::lock_guard<std::mutex> lock(ringMutex);
            if (!threadRunning) {
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
                if (displayLink) {
                    CVDisplayLinkStop(displayLink);
                    CVDisplayLinkRelease(displayLink);
                    displayLink = nullptr;
                }
#pragma clang diagnostic pop
                return;
            }
            stopRequested = true;
        }
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
        if (displayLink) {
            CVDisplayLinkStop(displayLink);
        }
#pragma clang diagnostic pop
        presentCv.notify_all();
        if (vblankSem) {
            dispatch_semaphore_signal(vblankSem);
        }
        if (presentThread.joinable()) presentThread.join();
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
        if (displayLink) {
            CVDisplayLinkRelease(displayLink);
            displayLink = nullptr;
        }
#pragma clang diagnostic pop
        if (vblankSem) {
            while (dispatch_semaphore_wait(vblankSem, DISPATCH_TIME_NOW) == 0) {}
        }
        vblankPending.store(false, std::memory_order_relaxed);
        std::lock_guard<std::mutex> lock(ringMutex);
        threadRunning = false;
        presentInFlightRing = -1;
        latestReadyRing = -1;
        prevReadyRing = -1;
    }

    void MailboxPresenter::destroyRing() {
        images.clear();
        views.clear();
        ring.clear();
        ringSerial.clear();
        presentInFlightRing = -1;
        latestReadyRing = -1;
        prevReadyRing = -1;
        nextRing = 0;
    }

    bool MailboxPresenter::setVsync(bool enabled) {
        if (vsyncMode == enabled) return false;
        vsyncMode = enabled;
        return true; // tell SurfaceTarget to recreate presenter cleanly for new vsync mode
    }

    bool MailboxPresenter::create(u32 requestedWidth, u32 requestedHeight, bool vsync) {
        stopPresentThread();
        vsyncMode = vsync;
        if (presentFence) waitFence(device, presentFence, "recreating mailbox presenter");
        destroyRing();

        // Hardware-benchmarked on Apple M4 + macOS 26 @ 165 Hz:
        // - IMMEDIATE (displaySyncEnabled=NO) causes 34-40 doubled frames (>9ms) and 25-45 collided frames (<3ms)
        //   every 1.5s under WindowServer compositing (visible stutter even at 3,000+ FPS).
        // - 3-drawable FIFO gives locked 6.06ms cadence but queues 3 VBlanks (~17.6 ms latency -> feels like 60 Hz).
        // - 2-drawable FIFO (displaySyncEnabled=YES, preferredImageCount=2) + dedicated MTLTexture ring images +
        //   fresh-sample delay before grabbing the latest rendered frame gives:
        //     * pMin=6.06 / p50=6.06 / p95=6.06 / pMax=6.06 ms (0 doubled, 0 dropped!)
        //     * ~8.3 ms display latency (less than half of 3-drawable FIFO)
        //     * uncapped 3,000-5,000+ FPS on device.queue with ZERO MTLHeap hazard stalls!
        // Env overrides for A/B comparison: ASTATINE_MACOS_PRESENT=immediate | presentAtTime | fifo3
        const char *modeEnv = std::getenv("ASTATINE_MACOS_PRESENT");
        const bool wantImmediate = modeEnv && std::strcmp(modeEnv, "immediate") == 0;
        const bool wantPresentAtTime = modeEnv && std::strcmp(modeEnv, "presentAtTime") == 0;
        const bool wantFifo3 = modeEnv && std::strcmp(modeEnv, "fifo3") == 0;
        useImmediateCVLink = !vsyncMode && useDedicatedQueue && (wantImmediate || wantPresentAtTime);
        usePresentAtTime = useImmediateCVLink && wantPresentAtTime && device.displayTiming;
        useLowLatFifoDelay = !vsyncMode && useDedicatedQueue && !useImmediateCVLink && !wantFifo3;
        const bool swapVsync = useImmediateCVLink ? false : (useDedicatedQueue ? true : vsyncMode);
        const u32 preferredImages = useLowLatFifoDelay ? 2u : 0u;
        if (!swapchain.create(requestedWidth, requestedHeight, swapVsync, preferredImages)) return false;

        width = swapchain.width;
        height = swapchain.height;
        format = swapchain.format;
        blitTarget = true;
        readSource = true;
        nominalHz = queryMainDisplayRefreshHz();

        const u32 count = ringImageCount();
        ring.reserve(count);
        ringSerial.assign(count, 0);
        images.reserve(count);
        views.reserve(count);
        for (u32 i = 0; i < count; i++) {
            // Dedicated VkDeviceMemory per ring image so MoltenVK creates standalone MTLTextures instead of
            // sub-allocating all ring slots (and depth/FBOs) into one shared 64 MB MTLHeap, which causes Apple
            // AGX/IOGPU per-heap hazard tracking to stall device.queue whenever presentQueue reads a ring image.
            auto image = std::make_unique<GpuImage>(
                device, allocator, width, height, 1, format, VK_IMAGE_ASPECT_COLOR_BIT,
                VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT |
                VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK_IMAGE_USAGE_SAMPLED_BIT,
                useDedicatedQueue, true);
            images.push_back(image->handle);
            views.push_back(image->view);
            ring.push_back(std::move(image));
        }
        transitionRingToGeneral();
        nextRing = 0;
        presentInFlightRing = -1;
        latestReadyRing = -1;
        prevReadyRing = -1;
        latestReadySerial = submittedSerial;
        presentedSerial = submittedSerial;
        swapchainOutOfDate.store(false, std::memory_order_release);
        profWindowStart = 0;
        profLastDone = 0;
        profCopyMaxNs = 0;
        profCopySumNs = 0;
        profWaitMaxNs = 0;
        profWaitSumNs = 0;
        profTimeouts = 0;
        profIntervals.clear();

        if (!vsyncMode && useDedicatedQueue) {
            startPresentThread();
        }
        const char *modeDesc = vsyncMode
                                   ? "fifo-sync"
                                   : (!useDedicatedQueue
                                          ? "immediate-fallback"
                                          : (useImmediateCVLink
                                                 ? (displayLink
                                                        ? (usePresentAtTime
                                                               ? "async-cvdisplaylink-presentAtTime"
                                                               : "async-cvdisplaylink-phaselocked")
                                                        : "async-timer-immediate")
                                                 : (useLowLatFifoDelay
                                                        ? "async-fifo2-lowlat"
                                                        : "async-hw-vsync-fifo3")));
        log::info("macOS Mailbox presenter: %ux%u (ring=%u, display=%.1f Hz, mode=%s, presentQ=%u)",
                  width, height, count, nominalHz, modeDesc,
                  useDedicatedQueue ? device.presentQueueFamily : device.queueFamily);
        return true;
    }

    void MailboxPresenter::transitionRingToGeneral() {
        if (ring.empty()) return;
        waitFence(device, presentFence, "initializing mailbox ring");
        check(vkResetFences(device.handle, 1, &presentFence), "vkResetFences");
        check(vkResetCommandPool(device.handle, presentPool, 0), "vkResetCommandPool");

        VkCommandBufferBeginInfo beginInfo{.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};
        beginInfo.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
        check(vkBeginCommandBuffer(presentCmd, &beginInfo), "vkBeginCommandBuffer");

        std::vector<VkImageMemoryBarrier> barriers(ring.size());
        for (std::size_t i = 0; i < ring.size(); i++) {
            auto &b = barriers[i];
            b.sType = VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER;
            b.srcAccessMask = 0;
            b.dstAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_TRANSFER_WRITE_BIT;
            b.oldLayout = VK_IMAGE_LAYOUT_UNDEFINED;
            b.newLayout = VK_IMAGE_LAYOUT_GENERAL;
            b.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
            b.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
            b.image = ring[i]->handle;
            b.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};
        }
        vkCmdPipelineBarrier(presentCmd, VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,
                             VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT,
                             0, 0, nullptr, 0, nullptr, static_cast<u32>(barriers.size()), barriers.data());
        check(vkEndCommandBuffer(presentCmd), "vkEndCommandBuffer");

        VkSubmitInfo submitInfo{.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO};
        submitInfo.commandBufferCount = 1;
        submitInfo.pCommandBuffers = &presentCmd;
        VkQueue q = useDedicatedQueue ? device.presentQueue : device.queue;
        if (!useDedicatedQueue) {
            std::lock_guard<std::mutex> queueLock(device.queueMutex);
            check(vkQueueSubmit(q, 1, &submitInfo, presentFence), "vkQueueSubmit");
        } else {
            check(vkQueueSubmit(q, 1, &submitInfo, presentFence), "vkQueueSubmit");
        }
        waitFence(device, presentFence, "initializing mailbox ring");
    }

    int MailboxPresenter::acquire(VkSemaphore) {
        if (ring.empty()) return -1;
        const u32 count = static_cast<u32>(ring.size());
        std::lock_guard<std::mutex> lock(ringMutex);
        for (u32 step = 0; step < count; step++) {
            u32 candidate = (nextRing + step) % count;
            int c = static_cast<int>(candidate);
            if (c == presentInFlightRing || c == latestReadyRing || c == prevReadyRing) continue;
            ringSerial[candidate] = 0;
            nextRing = (candidate + 1) % count;
            return c;
        }
        u32 idx = nextRing;
        ringSerial[idx] = 0;
        nextRing = (nextRing + 1) % count;
        return static_cast<int>(idx);
    }

    void MailboxPresenter::sync(SubmitSync &sync, VkCommandBuffer, u32 ringIndex, bool, bool presenting) {
        if (!presenting || !useDedicatedQueue || !renderTimeline || ringIndex >= ringSerial.size()) return;
        const u64 serial = ++submittedSerial;
        {
            std::lock_guard<std::mutex> lock(ringMutex);
            ringSerial[ringIndex] = serial;
        }
        sync.timeline = true;
        sync.signal(renderTimeline, serial);
    }

    bool MailboxPresenter::waitRenderSerial(u64 targetSerial) {
        if (!useDedicatedQueue || !renderTimeline || targetSerial == 0) return true;
        VkSemaphoreWaitInfo waitInfo{.sType = VK_STRUCTURE_TYPE_SEMAPHORE_WAIT_INFO};
        waitInfo.semaphoreCount = 1;
        waitInfo.pSemaphores = &renderTimeline;
        waitInfo.pValues = &targetSerial;
        for (int tries = 0; tries < 20; tries++) {
            VkResult res = vkWaitSemaphores(device.handle, &waitInfo, 100'000'000ull);
            if (res == VK_SUCCESS) return true;
            if (res != VK_TIMEOUT) {
                log::warn("MailboxPresenter: vkWaitSemaphores failed (%d)", static_cast<int>(res));
                return false;
            }
            std::lock_guard<std::mutex> lock(ringMutex);
            if (stopRequested) return false;
        }
        return false;
    }

    bool MailboxPresenter::present(u32 ringIndex) {
        if (ringIndex >= ring.size()) return true;
        if (vsyncMode || !useDedicatedQueue) {
            if (useDedicatedQueue && !waitRenderSerial(ringSerial[ringIndex])) return true;
            int swapIdx = swapchain.acquire(swapAcquire);
            if (swapIdx < 0) return false;
            waitFence(device, presentFence, "previous mailbox present");
            return copyAndPresent(ringIndex, swapIdx);
        }

        if (swapchainOutOfDate.load(std::memory_order_acquire)) {
            return false;
        }

        // Non-blocking MAILBOX publish (<100 ns): overwrites any older unpresented frame with the newest one.
        {
            std::lock_guard<std::mutex> lock(ringMutex);
            const u64 serial = ringSerial[ringIndex];
            if (latestReadyRing >= 0 && latestReadyRing != static_cast<int>(ringIndex)) {
                prevReadyRing = latestReadyRing;
            }
            latestReadyRing = static_cast<int>(ringIndex);
            latestReadySerial = serial;
        }
        presentCv.notify_one();
        return true;
    }

    void MailboxPresenter::presentLoop() {
        u64 fallbackNextTickNs = 0;
        const u64 fallbackPeriodNs = static_cast<u64>(1e9 / std::max(24.0, nominalHz));
        u64 lastScheduledVBlankMach = 0;
        while (true) {
            {
                std::unique_lock<std::mutex> lock(ringMutex);
                presentCv.wait(lock, [this] {
                    return stopRequested || (latestReadySerial > presentedSerial && latestReadyRing >= 0);
                });
                if (stopRequested) return;
            }

            u64 desiredPresentTimeNs = 0;
            if (useImmediateCVLink) {
                if (displayLink && vblankSem) {
                    // Wait for the hardware CVDisplayLink tick (25 ms safety timeout for display sleep).
                    dispatch_semaphore_wait(vblankSem, dispatch_time(DISPATCH_TIME_NOW, 25ll * NSEC_PER_MSEC));
                    vblankPending.store(false, std::memory_order_release);

                    // Phase-lock onto CVDisplayLink's exact hardware inOutputTime grid (6.0605 ms +/- 0.0002 ms @ 165 Hz)
                    // using mach_wait_until() to erase the ~1.5 ms CVDisplayLink callback wake jitter and prevent
                    // WindowServer 6ms/12ms frame-doubling/dropping judder.
                    u64 periodMach = measuredPeriodMach.load(std::memory_order_acquire);
                    if (periodMach == 0) periodMach = nominalPeriodMach.load(std::memory_order_relaxed);
                    const u64 outMach = lastOutputHostTime.load(std::memory_order_acquire);
                    if (outMach > 0 && periodMach > 0) {
                        const u64 periodNs = machToNanos(periodMach);
                        const u64 wakeLeadNs = std::min<u64>(1'200'000ull, (periodNs * 22) / 100);
                        const u64 commitMinLeadNs = std::min<u64>(450'000ull, periodNs / 10);
                        const u64 presentMarginNs = std::min<u64>(500'000ull, periodNs / 10);
                        const u64 wakeLeadMach = nanosToMach(wakeLeadNs);
                        const u64 commitMinLeadMach = nanosToMach(commitMinLeadNs);
                        const u64 nowMach = mach_absolute_time();
                        const u64 minSlotMach = lastScheduledVBlankMach > 0
                                                    ? lastScheduledVBlankMach + (periodMach * 3) / 4
                                                    : 0;
                        u64 targetVBlankMach = outMach;
                        while (targetVBlankMach > periodMach &&
                               targetVBlankMach - periodMach >= nowMach + commitMinLeadMach &&
                               targetVBlankMach - periodMach >= minSlotMach) {
                            targetVBlankMach -= periodMach;
                        }
                        while (targetVBlankMach < nowMach + commitMinLeadMach || targetVBlankMach < minSlotMach) {
                            targetVBlankMach += periodMach;
                        }
                        const u64 wakeMach = targetVBlankMach > wakeLeadMach ? targetVBlankMach - wakeLeadMach : 0;
                        if (wakeMach > nowMach && wakeMach - nowMach < periodMach * 2) {
                            mach_wait_until(wakeMach);
                        }
                        lastScheduledVBlankMach = targetVBlankMach;
                        if (usePresentAtTime) {
                            const u64 targetNs = machToNanos(targetVBlankMach);
                            if (targetNs > presentMarginNs) {
                                desiredPresentTimeNs = targetNs - presentMarginNs;
                            }
                        }
                    }
                } else {
                    const u64 now = prof::now();
                    if (fallbackNextTickNs == 0 || now >= fallbackNextTickNs + fallbackPeriodNs) {
                        fallbackNextTickNs = now + fallbackPeriodNs;
                    } else {
                        if (fallbackNextTickNs > now) {
                            std::this_thread::sleep_for(std::chrono::nanoseconds(fallbackNextTickNs - now));
                        }
                        fallbackNextTickNs += fallbackPeriodNs;
                    }
                }
                {
                    std::lock_guard<std::mutex> lock(ringMutex);
                    if (stopRequested) return;
                }
            }

            // Acquire a swapchain drawable OFF the render thread and OFF device.queue.
            // In IMMEDIATE mode (displaySyncEnabled=NO), this returns in < 50 us with zero FIFO queue buildup.
            int swapIdx = swapchain.acquireTimed(swapAcquire, 50'000'000ull);
            if (swapIdx == -2) {
                if (prof::enabled) profTimeouts++;
                continue;
            }
            if (swapIdx < 0) {
                swapchainOutOfDate.store(true, std::memory_order_release);
                std::unique_lock<std::mutex> lock(ringMutex);
                presentCv.wait(lock, [this] { return stopRequested; });
                return;
            }

            // Ensure the previous copy on presentQueue finished before reusing presentCmd and releasing its ring slot.
            // In 2-drawable FIFO mode, MoltenVK calls [CAMetalLayer nextDrawable] lazily inside vkQueueSubmit, so
            // presentFence completes right after the previous hardware VBlank unlocked a drawable (+0.15 ms).
            waitFence(device, presentFence, "async mailbox present");

            // Low-latency fresh-sample delay for 2-drawable FIFO: wait ~55% of one refresh period (3.3 ms @ 165 Hz,
            // capped at 3.5 ms) after the previous VBlank before picking the freshest completed frame from device.queue.
            // Leaves ~2.6 ms of headroom before the next VBlank (zero missed VBlanks, locked 6.06/6.06/6.06 ms) while
            // cutting display latency from ~17.6 ms (3-dr FIFO) down to ~8.3 ms!
            if (useLowLatFifoDelay) {
                const u64 periodNs = static_cast<u64>(1e9 / std::max(24.0, nominalHz));
                const u64 delayNs = std::min<u64>(3'500'000ull, (periodNs * 55) / 100);
                if (delayNs > 0) {
                    mach_wait_until(mach_absolute_time() + nanosToMach(delayNs));
                }
                {
                    std::lock_guard<std::mutex> lock(ringMutex);
                    if (stopRequested) return;
                }
            }

            // Query the latest GPU-completed serial WITHOUT blocking: at high FPS (> display Hz), a frame
            // from ~0.3 ms ago is already 100% finished on device.queue, eliminating waitRenderSerial jitter
            // while holding the CAMetalDrawable so every 120/144/165/240 Hz VSync hits on time.
            u64 completedSerial = 0;
            if (vkGetSemaphoreCounterValue && renderTimeline) {
                vkGetSemaphoreCounterValue(device.handle, renderTimeline, &completedSerial);
            }

            // Grab the freshest ALREADY-COMPLETED rendered frame available right at this VSync instant!
            // Fall back to waiting on latestReadyRing only when FPS <= display Hz (no newer completed frame yet).
            int ringIdx = -1;
            u64 targetSerial = 0;
            bool alreadyCompleted = false;
            {
                std::lock_guard<std::mutex> lock(ringMutex);
                if (stopRequested) return;
                u64 bestCompletedSerial = presentedSerial;
                int bestCompletedIdx = -1;
                for (std::size_t i = 0; i < ringSerial.size(); i++) {
                    u64 s = ringSerial[i];
                    if (s > bestCompletedSerial && s <= completedSerial) {
                        bestCompletedSerial = s;
                        bestCompletedIdx = static_cast<int>(i);
                    }
                }
                if (bestCompletedIdx >= 0) {
                    ringIdx = bestCompletedIdx;
                    targetSerial = bestCompletedSerial;
                    alreadyCompleted = true;
                } else {
                    ringIdx = latestReadyRing;
                    targetSerial = latestReadySerial;
                }
                presentedSerial = targetSerial;
                presentInFlightRing = ringIdx;
            }
            if (ringIdx < 0 || static_cast<std::size_t>(ringIdx) >= ring.size()) continue;

            // Wait for device.queue (MTLCommandQueue #0) only if we fell back to an in-flight frame.
            const u64 tw0 = prof::enabled ? prof::now() : 0;
            if (!alreadyCompleted && !waitRenderSerial(targetSerial)) {
                std::lock_guard<std::mutex> lock(ringMutex);
                presentInFlightRing = -1;
                if (stopRequested) return;
                continue;
            }
            const u64 t0 = prof::enabled ? prof::now() : 0;

            const u32 presentId = ++presentIdCounter;
            bool ok = copyAndPresent(static_cast<u32>(ringIdx), swapIdx, desiredPresentTimeNs, presentId);
            if (!ok) {
                swapchainOutOfDate.store(true, std::memory_order_release);
                std::unique_lock<std::mutex> lock(ringMutex);
                presentInFlightRing = -1;
                presentCv.wait(lock, [this] { return stopRequested; });
                return;
            }

            if (prof::enabled) {
                const u64 t1 = prof::now();
                const u64 waitDt = t0 - tw0;
                const u64 copyDt = t1 - t0;
                profWaitSumNs += waitDt;
                if (waitDt > profWaitMaxNs) profWaitMaxNs = waitDt;
                profCopySumNs += copyDt;
                if (copyDt > profCopyMaxNs) profCopyMaxNs = copyDt;
                if (profWindowStart == 0) profWindowStart = t1;
                if (profLastDone != 0) profIntervals.push_back(t1 - profLastDone);
                profLastDone = t1;
                if (t1 - profWindowStart >= 2'000'000'000ull && !profIntervals.empty()) {
                    std::sort(profIntervals.begin(), profIntervals.end());
                    std::size_t sz = profIntervals.size();
                    double spanSec = static_cast<double>(t1 - profWindowStart) / 1e9;
                    double hz = static_cast<double>(sz) / std::max(0.001, spanSec);
                    u64 p50 = profIntervals[sz / 2];
                    u64 p95 = profIntervals[std::min(sz - 1, static_cast<std::size_t>((sz - 1) * 0.95))];
                    u64 p99 = profIntervals[std::min(sz - 1, static_cast<std::size_t>((sz - 1) * 0.99))];
                    u64 pMin = profIntervals.front();
                    u64 pMax = profIntervals.back();
                    log::info("[display] presentHz=%.1f (nom=%.1f) interval(ms): min=%.2f p50=%.2f p95=%.2f p99=%.2f max=%.2f | tlWait(ms): avg=%.3f max=%.3f | copyPresent(ms): avg=%.3f max=%.3f | timeouts=%llu",
                              hz, nominalHz, pMin / 1e6, p50 / 1e6, p95 / 1e6, p99 / 1e6, pMax / 1e6,
                              (static_cast<double>(profWaitSumNs) / static_cast<double>(sz)) / 1e6,
                              profWaitMaxNs / 1e6,
                              (static_cast<double>(profCopySumNs) / static_cast<double>(sz)) / 1e6,
                              profCopyMaxNs / 1e6,
                              static_cast<unsigned long long>(profTimeouts));
                    profIntervals.clear();
                    profWaitSumNs = 0;
                    profWaitMaxNs = 0;
                    profCopySumNs = 0;
                    profCopyMaxNs = 0;
                    profTimeouts = 0;
                    profWindowStart = t1;
                }
            }
        }
    }

    bool MailboxPresenter::copyAndPresent(u32 ringIndex, int swapIdx, u64 desiredPresentTimeNs, u32 presentId) {
        check(vkResetFences(device.handle, 1, &presentFence), "vkResetFences");
        check(vkResetCommandPool(device.handle, presentPool, 0), "vkResetCommandPool");

        VkCommandBufferBeginInfo beginInfo{.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};
        beginInfo.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
        check(vkBeginCommandBuffer(presentCmd, &beginInfo), "vkBeginCommandBuffer");

        VkImage srcImage = ring[ringIndex]->handle;
        VkImage dstImage = swapchain.images[static_cast<std::size_t>(swapIdx)];

        VkImageMemoryBarrier pre{};
        pre.sType = VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER;
        pre.srcAccessMask = 0;
        pre.dstAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
        pre.oldLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        pre.newLayout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        pre.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        pre.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        pre.image = dstImage;
        pre.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};

        vkCmdPipelineBarrier(presentCmd,
                             VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,
                             VK_PIPELINE_STAGE_TRANSFER_BIT,
                             0, 0, nullptr, 0, nullptr, 1, &pre);

        VkImageCopy copy{};
        copy.srcSubresource = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1};
        copy.dstSubresource = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1};
        copy.extent = {width, height, 1};
        vkCmdCopyImage(presentCmd, srcImage, VK_IMAGE_LAYOUT_GENERAL,
                       dstImage, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, 1, &copy);

        VkImageMemoryBarrier post{};
        post.sType = VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER;
        post.srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT;
        post.dstAccessMask = 0;
        post.oldLayout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        post.newLayout = VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;
        post.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        post.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        post.image = dstImage;
        post.subresourceRange = {VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1};

        vkCmdPipelineBarrier(presentCmd,
                             VK_PIPELINE_STAGE_TRANSFER_BIT,
                             VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,
                             0, 0, nullptr, 0, nullptr, 1, &post);

        check(vkEndCommandBuffer(presentCmd), "vkEndCommandBuffer");

        VkPipelineStageFlags waitStage = VK_PIPELINE_STAGE_TRANSFER_BIT;
        VkSemaphore signalSem = swapchain.presentSemaphore(static_cast<u32>(swapIdx));
        VkSubmitInfo submitInfo{.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO};
        submitInfo.waitSemaphoreCount = 1;
        submitInfo.pWaitSemaphores = &swapAcquire;
        submitInfo.pWaitDstStageMask = &waitStage;
        submitInfo.commandBufferCount = 1;
        submitInfo.pCommandBuffers = &presentCmd;
        submitInfo.signalSemaphoreCount = 1;
        submitInfo.pSignalSemaphores = &signalSem;

        VkQueue targetQueue = useDedicatedQueue ? device.presentQueue : device.queue;
        if (!useDedicatedQueue) {
            std::lock_guard<std::mutex> queueLock(device.queueMutex);
            check(vkQueueSubmit(targetQueue, 1, &submitInfo, presentFence), "vkQueueSubmit");
            return swapchain.presentOnQueue(static_cast<u32>(swapIdx), targetQueue, desiredPresentTimeNs, presentId);
        }
        check(vkQueueSubmit(targetQueue, 1, &submitInfo, presentFence), "vkQueueSubmit");
        return swapchain.presentOnQueue(static_cast<u32>(swapIdx), targetQueue, desiredPresentTimeNs, presentId);
    }
} // namespace at

#endif
