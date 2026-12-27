#pragma once

#include <thread>

namespace at {
    void lowerPriority(std::thread &thread);
    void lowerCurrentThreadPriority();
    void normalCurrentThreadPriority();
    void raiseCurrentThreadPriority();
} // namespace at
