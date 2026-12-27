package dev.cbui.render;

import dev.cbui.Cbui;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;

/**
 * Sets the game's process/thread priority for low frame-time variance:
 * <ul>
 *   <li>Windows: ABOVE_NORMAL_PRIORITY_CLASS via kernel32.</li>
 *   <li>macOS (Apple Silicon): QOS_CLASS_USER_INTERACTIVE via libSystem {@code pthread_set_qos_class_self_np}, keeping the
 *       render/game loop on Performance (P) cores instead of Efficiency (E) cores.</li>
 * </ul>
 * Uses {@code java.lang.foreign} by reflection because this mod targets Java 8 bytecode.
 */
public final class GamePriority {
  private static final int NORMAL_PRIORITY_CLASS = 0x20;
  private static final int ABOVE_NORMAL_PRIORITY_CLASS = 0x8000;
  // macOS <sys/qos.h>: QOS_CLASS_USER_INTERACTIVE = 0x21, QOS_CLASS_DEFAULT = 0x15
  private static final int MAC_QOS_USER_INTERACTIVE = 0x21;
  private static final int MAC_QOS_DEFAULT = 0x15;

  private static boolean initialised;
  private static MethodHandle setPriorityClass;
  private static Object currentProcess;
  private static MethodHandle macSetQosSelf;

  private GamePriority() {}

  public static synchronized void apply(boolean aboveNormal) {
    try {
      if (!initialised) {
        initialised = true;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) initWindows();
        else if (os.contains("mac") || os.contains("darwin")) initMacos();
      }
      if (setPriorityClass != null) {
        setPriorityClass.invokeWithArguments(currentProcess, aboveNormal ? ABOVE_NORMAL_PRIORITY_CLASS : NORMAL_PRIORITY_CLASS);
      } else if (macSetQosSelf != null) {
        macSetQosSelf.invokeWithArguments(aboveNormal ? MAC_QOS_USER_INTERACTIVE : MAC_QOS_DEFAULT, 0);
      }
    } catch (Throwable error) {
      setPriorityClass = null;
      macSetQosSelf = null;
      Cbui.reportOnce("process priority", error);
    }
  }

  private static void initWindows() throws Throwable {
    Class<?> linkerType, arenaType, lookupType, descriptorType, layoutType, valueLayoutType, segmentType, optionType;
    try {
      linkerType = Class.forName("java.lang.foreign.Linker");
    } catch (ClassNotFoundException olderJava) {
      return;
    }
    arenaType = Class.forName("java.lang.foreign.Arena");
    lookupType = Class.forName("java.lang.foreign.SymbolLookup");
    descriptorType = Class.forName("java.lang.foreign.FunctionDescriptor");
    layoutType = Class.forName("java.lang.foreign.MemoryLayout");
    valueLayoutType = Class.forName("java.lang.foreign.ValueLayout");
    segmentType = Class.forName("java.lang.foreign.MemorySegment");
    optionType = Class.forName("java.lang.foreign.Linker$Option");

    Object linker = linkerType.getMethod("nativeLinker").invoke(null);
    Object arena = arenaType.getMethod("global").invoke(null);
    Object kernel32 = lookupType.getMethod("libraryLookup", String.class, arenaType).invoke(null, "kernel32", arena);
    Method find = lookupType.getMethod("find", String.class);
    Object address = valueLayoutType.getField("ADDRESS").get(null);
    Object javaInt = valueLayoutType.getField("JAVA_INT").get(null);
    Method describe = descriptorType.getMethod("of", layoutType, Array.newInstance(layoutType, 0).getClass());
    Object noOptions = Array.newInstance(optionType, 0);
    Method downcall = linkerType.getMethod("downcallHandle", segmentType, descriptorType, noOptions.getClass());

    Object noArguments = Array.newInstance(layoutType, 0);
    Object oneHandleOneInt = Array.newInstance(layoutType, 2);
    Array.set(oneHandleOneInt, 0, address);
    Array.set(oneHandleOneInt, 1, javaInt);

    MethodHandle getCurrentProcess = (MethodHandle) downcall.invoke(linker, ((Optional<?>) find.invoke(kernel32, "GetCurrentProcess")).get(),
        describe.invoke(null, address, noArguments), noOptions);
    setPriorityClass = (MethodHandle) downcall.invoke(linker, ((Optional<?>) find.invoke(kernel32, "SetPriorityClass")).get(),
        describe.invoke(null, javaInt, oneHandleOneInt), noOptions);
    currentProcess = getCurrentProcess.invokeWithArguments();
  }

  private static void initMacos() throws Throwable {
    Class<?> linkerType, lookupType, descriptorType, layoutType, valueLayoutType, segmentType, optionType;
    try {
      linkerType = Class.forName("java.lang.foreign.Linker");
    } catch (ClassNotFoundException olderJava) {
      return;
    }
    lookupType = Class.forName("java.lang.foreign.SymbolLookup");
    descriptorType = Class.forName("java.lang.foreign.FunctionDescriptor");
    layoutType = Class.forName("java.lang.foreign.MemoryLayout");
    valueLayoutType = Class.forName("java.lang.foreign.ValueLayout");
    segmentType = Class.forName("java.lang.foreign.MemorySegment");
    optionType = Class.forName("java.lang.foreign.Linker$Option");

    Object linker = linkerType.getMethod("nativeLinker").invoke(null);
    Object stdlib = linkerType.getMethod("defaultLookup").invoke(linker);
    Optional<?> sym = (Optional<?>) lookupType.getMethod("find", String.class).invoke(stdlib, "pthread_set_qos_class_self_np");
    if (!sym.isPresent()) return;

    Object javaInt = valueLayoutType.getField("JAVA_INT").get(null);
    Object twoInts = Array.newInstance(layoutType, 2);
    Array.set(twoInts, 0, javaInt);
    Array.set(twoInts, 1, javaInt);
    Method describe = descriptorType.getMethod("of", layoutType, Array.newInstance(layoutType, 0).getClass());
    Object noOptions = Array.newInstance(optionType, 0);
    Method downcall = linkerType.getMethod("downcallHandle", segmentType, descriptorType, noOptions.getClass());
    macSetQosSelf = (MethodHandle) downcall.invoke(linker, sym.get(), describe.invoke(null, javaInt, twoInts), noOptions);
  }
}
