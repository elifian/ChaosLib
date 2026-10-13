package dev.elifian.chaoslib.common.engine.gpu.vk;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.EXTMemoryObjectFD;
import org.lwjgl.opengl.EXTMemoryObjectWin32;
import org.lwjgl.opengl.EXTSemaphoreFD;
import org.lwjgl.opengl.EXTSemaphoreWin32;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.Platform;
import org.lwjgl.vulkan.KHRExternalMemoryFd;
import org.lwjgl.vulkan.KHRExternalMemoryWin32;
import org.lwjgl.vulkan.KHRExternalSemaphoreFd;
import org.lwjgl.vulkan.KHRExternalSemaphoreWin32;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkApplicationInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkDeviceQueueCreateInfo;
import org.lwjgl.vulkan.VkExtensionProperties;
import org.lwjgl.vulkan.VkInstance;
import org.lwjgl.vulkan.VkInstanceCreateInfo;
import org.lwjgl.vulkan.VkMemoryGetFdInfoKHR;
import org.lwjgl.vulkan.VkMemoryGetWin32HandleInfoKHR;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceFeatures;
import org.lwjgl.vulkan.VkPhysicalDeviceIDProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties2;
import org.lwjgl.vulkan.VkPhysicalDevicePushDescriptorPropertiesKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkQueueFamilyProperties;
import org.lwjgl.vulkan.VkSemaphoreGetFdInfoKHR;
import org.lwjgl.vulkan.VkSemaphoreGetWin32HandleInfoKHR;
import sun.misc.Unsafe;

import static org.lwjgl.vulkan.VK10.*;

final class ChaosVkDevice implements AutoCloseable {
    private static final int SETUP_STACK_BYTES = 1 << 20;

    private final VkInstance instance;
    final VkPhysicalDevice physical;
    final VkDevice device;
    final VkQueue queue;
    final int queueFamily;
    final long commandPool;
    final String name;
    final boolean asyncQueue;
    final int maxPushDescriptors;
    final long uniformAlignment;
    final long storageAlignment;
    final long texelAlignment;
    private final VkPhysicalDeviceMemoryProperties memory;
    private final boolean win32;

    private ChaosVkDevice(VkInstance instance, VkPhysicalDevice physical, VkDevice device, int queueFamily,
                          boolean asyncQueue, long commandPool, String name, int maxPushDescriptors,
                          VkPhysicalDeviceProperties properties, boolean win32) {
        this.instance = instance;
        this.physical = physical;
        this.device = device;
        this.queueFamily = queueFamily;
        this.asyncQueue = asyncQueue;
        this.commandPool = commandPool;
        this.name = name;
        this.maxPushDescriptors = maxPushDescriptors;
        this.uniformAlignment = properties.limits().minUniformBufferOffsetAlignment();
        this.storageAlignment = properties.limits().minStorageBufferOffsetAlignment();
        this.texelAlignment = properties.limits().minTexelBufferOffsetAlignment();
        this.win32 = win32;
        this.memory = VkPhysicalDeviceMemoryProperties.calloc();
        vkGetPhysicalDeviceMemoryProperties(physical, this.memory);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer queuePointer = stack.mallocPointer(1);
            vkGetDeviceQueue(device, queueFamily, 0, queuePointer);
            this.queue = new VkQueue(queuePointer.get(0), device);
        }
    }

    static ChaosVkDevice open() throws ChaosVkException {
        boolean win32 = switch (Platform.get()) {
            case LINUX -> false;
            case WINDOWS -> true;
            default -> throw new ChaosVkException("Vulkan interop is only available on Linux and Windows");
        };
        GLCapabilities caps = GL.getCapabilities();
        if (!caps.GL_EXT_memory_object || !caps.GL_EXT_semaphore
                || (win32 ? !caps.GL_EXT_memory_object_win32 || !caps.GL_EXT_semaphore_win32
                : !caps.GL_EXT_memory_object_fd || !caps.GL_EXT_semaphore_fd)) {
            throw new ChaosVkException("the OpenGL driver cannot import Vulkan memory and semaphores");
        }
        byte[] glDevice = new byte[EXTMemoryObject.GL_UUID_SIZE_EXT];
        byte[] glDriver = new byte[EXTMemoryObject.GL_UUID_SIZE_EXT];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer uuid = stack.malloc(EXTMemoryObject.GL_UUID_SIZE_EXT);
            EXTMemoryObject.glGetUnsignedBytei_vEXT(EXTMemoryObject.GL_DEVICE_UUID_EXT, 0, uuid);
            uuid.get(glDevice);
            uuid.clear();
            EXTMemoryObject.glGetUnsignedBytevEXT(EXTMemoryObject.GL_DRIVER_UUID_EXT, uuid);
            uuid.get(glDriver);
        }

        try {
            VK.getFunctionProvider();
        } catch (IllegalStateException notLoaded) {
            try {
                VK.create();
            } catch (Throwable failure) {
                throw new ChaosVkException("no Vulkan loader: " + failure.getMessage());
            }
        }
        if (VK.getInstanceVersionSupported() < VK12.VK_API_VERSION_1_2) {
            throw new ChaosVkException("the Vulkan loader is older than 1.2");
        }
        return onLargeStack(() -> {
            VkInstance instance = createInstance();
            try {
                return openDevice(instance, glDevice, glDriver, win32);
            } catch (ChaosVkException | RuntimeException failure) {
                vkDestroyInstance(instance, null);
                throw failure;
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static ThreadLocal<MemoryStack> threadStacks() throws ChaosVkException {
        try {
            Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            Unsafe unsafe = (Unsafe) unsafeField.get(null);
            Field stacks = MemoryStack.class.getDeclaredField("TLS");
            return (ThreadLocal<MemoryStack>) unsafe.getObject(unsafe.staticFieldBase(stacks),
                    unsafe.staticFieldOffset(stacks));
        } catch (ReflectiveOperationException | RuntimeException failure) {
            throw new ChaosVkException("cannot enlarge the LWJGL stack: " + failure);
        }
    }

    private interface Opening {
        ChaosVkDevice open() throws ChaosVkException;
    }

    private static ChaosVkDevice onLargeStack(Opening opening) throws ChaosVkException {
        ThreadLocal<MemoryStack> stacks = threadStacks();
        Object[] outcome = new Object[1];
        Thread thread = new Thread(() -> {
            try {
                stacks.set(MemoryStack.create(SETUP_STACK_BYTES));
                outcome[0] = opening.open();
            } catch (ChaosVkException | RuntimeException | LinkageError | OutOfMemoryError failure) {
                outcome[0] = failure;
            }
        }, "ChaosLib Vulkan setup");
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ChaosVkException("interrupted while opening the device");
        }
        if (outcome[0] instanceof ChaosVkDevice device) {
            return device;
        }
        if (outcome[0] instanceof ChaosVkException failure) {
            throw failure;
        }
        Throwable failure = (Throwable) outcome[0];
        throw new ChaosVkException(failure.getClass().getSimpleName() + ": " + failure.getMessage());
    }

    private static VkInstance createInstance() throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkApplicationInfo application = VkApplicationInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationName(stack.UTF8("ChaosLib"))
                    .pEngineName(stack.UTF8("ChaosLib"))
                    .apiVersion(VK12.VK_API_VERSION_1_2);
            VkInstanceCreateInfo info = VkInstanceCreateInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationInfo(application);
            PointerBuffer pointer = stack.mallocPointer(1);
            check(vkCreateInstance(info, null, pointer), "vkCreateInstance");
            return new VkInstance(pointer.get(0), info);
        }
    }

    private static ChaosVkDevice openDevice(VkInstance instance, byte[] glDevice, byte[] glDriver, boolean win32)
            throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.mallocInt(1);
            check(vkEnumeratePhysicalDevices(instance, count, null), "vkEnumeratePhysicalDevices");
            PointerBuffer handles = stack.mallocPointer(count.get(0));
            check(vkEnumeratePhysicalDevices(instance, count, handles), "vkEnumeratePhysicalDevices");
            for (int index = 0; index < handles.capacity(); index++) {
                VkPhysicalDevice physical = new VkPhysicalDevice(handles.get(index), instance);
                VkPhysicalDeviceIDProperties ids = VkPhysicalDeviceIDProperties.calloc(stack).sType$Default();
                VkPhysicalDevicePushDescriptorPropertiesKHR push =
                        VkPhysicalDevicePushDescriptorPropertiesKHR.calloc(stack).sType$Default();
                ids.pNext(push.address());
                VkPhysicalDeviceProperties2 properties = VkPhysicalDeviceProperties2.calloc(stack)
                        .sType$Default()
                        .pNext(ids.address());
                VK11.vkGetPhysicalDeviceProperties2(physical, properties);
                if (!matches(ids.deviceUUID(), glDevice) || !matches(ids.driverUUID(), glDriver)) {
                    continue;
                }
                if (properties.properties().apiVersion() < VK12.VK_API_VERSION_1_2) {
                    throw new ChaosVkException(
                            "the device supports Vulkan " + version(properties.properties().apiVersion()));
                }
                String[] extensions = win32
                        ? new String[]{KHRPushDescriptor.VK_KHR_PUSH_DESCRIPTOR_EXTENSION_NAME,
                        KHRExternalMemoryWin32.VK_KHR_EXTERNAL_MEMORY_WIN32_EXTENSION_NAME,
                        KHRExternalSemaphoreWin32.VK_KHR_EXTERNAL_SEMAPHORE_WIN32_EXTENSION_NAME}
                        : new String[]{KHRPushDescriptor.VK_KHR_PUSH_DESCRIPTOR_EXTENSION_NAME,
                        KHRExternalMemoryFd.VK_KHR_EXTERNAL_MEMORY_FD_EXTENSION_NAME,
                        KHRExternalSemaphoreFd.VK_KHR_EXTERNAL_SEMAPHORE_FD_EXTENSION_NAME};
                requireExtensions(physical, extensions);
                return createDevice(instance, physical, extensions, push.maxPushDescriptors(),
                        properties.properties(), win32);
            }
        }
        throw new ChaosVkException("no Vulkan device matches the OpenGL device");
    }

    private static ChaosVkDevice createDevice(VkInstance instance, VkPhysicalDevice physical, String[] extensions,
                                              int maxPushDescriptors, VkPhysicalDeviceProperties properties,
                                              boolean win32) throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.mallocInt(1);
            vkGetPhysicalDeviceQueueFamilyProperties(physical, count, null);
            VkQueueFamilyProperties.Buffer families = VkQueueFamilyProperties.malloc(count.get(0), stack);
            vkGetPhysicalDeviceQueueFamilyProperties(physical, count, families);
            int family = -1;
            boolean async = false;
            for (int index = 0; index < families.capacity(); index++) {
                int flags = families.get(index).queueFlags();
                if ((flags & VK_QUEUE_COMPUTE_BIT) == 0) {
                    continue;
                }
                boolean dedicated = (flags & VK_QUEUE_GRAPHICS_BIT) == 0;
                if (family < 0 || (dedicated && !async)) {
                    family = index;
                    async = dedicated;
                }
            }
            if (family < 0) {
                throw new ChaosVkException("the device has no compute queue");
            }

            VkPhysicalDeviceFeatures supported = VkPhysicalDeviceFeatures.calloc(stack);
            vkGetPhysicalDeviceFeatures(physical, supported);
            VkPhysicalDeviceFeatures enabled = VkPhysicalDeviceFeatures.calloc(stack)
                    .robustBufferAccess(supported.robustBufferAccess())
                    .shaderStorageImageExtendedFormats(supported.shaderStorageImageExtendedFormats());
            VkDeviceQueueCreateInfo.Buffer queues = VkDeviceQueueCreateInfo.calloc(1, stack)
                    .sType$Default()
                    .queueFamilyIndex(family)
                    .pQueuePriorities(stack.floats(1.0f));
            PointerBuffer names = stack.mallocPointer(extensions.length);
            for (String extension : extensions) {
                names.put(stack.UTF8(extension));
            }
            names.flip();
            VkDeviceCreateInfo info = VkDeviceCreateInfo.calloc(stack)
                    .sType$Default()
                    .pQueueCreateInfos(queues)
                    .ppEnabledExtensionNames(names)
                    .pEnabledFeatures(enabled);
            PointerBuffer pointer = stack.mallocPointer(1);
            check(vkCreateDevice(physical, info, null, pointer), "vkCreateDevice");
            VkDevice device = new VkDevice(pointer.get(0), physical, info, VK12.VK_API_VERSION_1_2);

            VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT)
                    .queueFamilyIndex(family);
            long[] pool = new long[1];
            int result = vkCreateCommandPool(device, poolInfo, null, pool);
            if (result != VK_SUCCESS) {
                vkDestroyDevice(device, null);
                throw new ChaosVkException("vkCreateCommandPool failed: " + result);
            }
            return new ChaosVkDevice(instance, physical, device, family, async, pool[0],
                    properties.deviceNameString(), maxPushDescriptors, properties, win32);
        }
    }

    private static void requireExtensions(VkPhysicalDevice physical, String[] required) throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.mallocInt(1);
            check(vkEnumerateDeviceExtensionProperties(physical, (ByteBuffer) null, count, null),
                    "vkEnumerateDeviceExtensionProperties");
            try (VkExtensionProperties.Buffer available = VkExtensionProperties.malloc(count.get(0))) {
                check(vkEnumerateDeviceExtensionProperties(physical, (ByteBuffer) null, count, available),
                        "vkEnumerateDeviceExtensionProperties");
                for (String extension : required) {
                    boolean found = false;
                    for (VkExtensionProperties properties : available) {
                        if (properties.extensionNameString().equals(extension)) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        throw new ChaosVkException("the device lacks " + extension);
                    }
                }
            }
        }
    }

    int memoryType(int typeBits, int required) {
        for (int index = 0; index < this.memory.memoryTypeCount(); index++) {
            if ((typeBits & (1 << index)) != 0
                    && (this.memory.memoryTypes(index).propertyFlags() & required) == required) {
                return index;
            }
        }
        return -1;
    }

    int externalMemoryHandleType() {
        return this.win32 ? VK11.VK_EXTERNAL_MEMORY_HANDLE_TYPE_OPAQUE_WIN32_KMT_BIT
                : VK11.VK_EXTERNAL_MEMORY_HANDLE_TYPE_OPAQUE_FD_BIT;
    }

    int externalSemaphoreHandleType() {
        return this.win32 ? VK11.VK_EXTERNAL_SEMAPHORE_HANDLE_TYPE_OPAQUE_WIN32_KMT_BIT
                : VK11.VK_EXTERNAL_SEMAPHORE_HANDLE_TYPE_OPAQUE_FD_BIT;
    }

    int importMemory(long memory, long allocationSize, boolean dedicated) throws ChaosVkException {
        int glMemory = EXTMemoryObject.glCreateMemoryObjectsEXT();
        if (dedicated) {
            EXTMemoryObject.glMemoryObjectParameterivEXT(glMemory, EXTMemoryObject.GL_DEDICATED_MEMORY_OBJECT_EXT,
                    new int[]{1});
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (this.win32) {
                PointerBuffer handle = stack.mallocPointer(1);
                VkMemoryGetWin32HandleInfoKHR info = VkMemoryGetWin32HandleInfoKHR.calloc(stack)
                        .sType$Default()
                        .memory(memory)
                        .handleType(externalMemoryHandleType());
                checkImport(KHRExternalMemoryWin32.vkGetMemoryWin32HandleKHR(this.device, info, handle), glMemory);
                EXTMemoryObjectWin32.glImportMemoryWin32HandleEXT(glMemory, allocationSize,
                        EXTMemoryObjectWin32.GL_HANDLE_TYPE_OPAQUE_WIN32_KMT_EXT, handle.get(0));
            } else {
                IntBuffer fd = stack.mallocInt(1);
                VkMemoryGetFdInfoKHR info = VkMemoryGetFdInfoKHR.calloc(stack)
                        .sType$Default()
                        .memory(memory)
                        .handleType(externalMemoryHandleType());
                checkImport(KHRExternalMemoryFd.vkGetMemoryFdKHR(this.device, info, fd), glMemory);
                EXTMemoryObjectFD.glImportMemoryFdEXT(glMemory, allocationSize,
                        EXTMemoryObjectFD.GL_HANDLE_TYPE_OPAQUE_FD_EXT, fd.get(0));
            }
        }
        return glMemory;
    }

    int importSemaphore(long semaphore, int glSemaphore) throws ChaosVkException {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (this.win32) {
                PointerBuffer handle = stack.mallocPointer(1);
                VkSemaphoreGetWin32HandleInfoKHR info = VkSemaphoreGetWin32HandleInfoKHR.calloc(stack)
                        .sType$Default()
                        .semaphore(semaphore)
                        .handleType(externalSemaphoreHandleType());
                check(KHRExternalSemaphoreWin32.vkGetSemaphoreWin32HandleKHR(this.device, info, handle),
                        "vkGetSemaphoreWin32HandleKHR");
                EXTSemaphoreWin32.glImportSemaphoreWin32HandleEXT(glSemaphore,
                        EXTSemaphoreWin32.GL_HANDLE_TYPE_OPAQUE_WIN32_KMT_EXT, handle.get(0));
            } else {
                IntBuffer fd = stack.mallocInt(1);
                VkSemaphoreGetFdInfoKHR info = VkSemaphoreGetFdInfoKHR.calloc(stack)
                        .sType$Default()
                        .semaphore(semaphore)
                        .handleType(externalSemaphoreHandleType());
                check(KHRExternalSemaphoreFd.vkGetSemaphoreFdKHR(this.device, info, fd), "vkGetSemaphoreFdKHR");
                EXTSemaphoreFD.glImportSemaphoreFdEXT(glSemaphore, EXTSemaphoreFD.GL_HANDLE_TYPE_OPAQUE_FD_EXT,
                        fd.get(0));
            }
        }
        return glSemaphore;
    }

    private static void checkImport(int result, int glMemory) throws ChaosVkException {
        if (result != VK_SUCCESS) {
            EXTMemoryObject.glDeleteMemoryObjectsEXT(glMemory);
            throw new ChaosVkException("exporting Vulkan memory failed: " + result);
        }
    }

    static void check(int result, String call) throws ChaosVkException {
        if (result != VK_SUCCESS) {
            throw new ChaosVkException(call + " failed: " + result);
        }
    }

    private static boolean matches(ByteBuffer vulkan, byte[] gl) {
        byte[] bytes = new byte[gl.length];
        vulkan.get(vulkan.position(), bytes);
        return Arrays.equals(bytes, gl);
    }

    private static String version(int version) {
        return VK_VERSION_MAJOR(version) + "." + VK_VERSION_MINOR(version);
    }

    @Override
    public void close() {
        vkDeviceWaitIdle(this.device);
        vkDestroyCommandPool(this.device, this.commandPool, null);
        vkDestroyDevice(this.device, null);
        vkDestroyInstance(this.instance, null);
        this.memory.free();
    }
}
