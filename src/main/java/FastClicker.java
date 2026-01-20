import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import static java.lang.foreign.ValueLayout.*;

public class FastClicker {
    // 1. Define the Native Linker
    private static final Linker LINKER = Linker.nativeLinker();
    private static final SymbolLookup STDLIB = Linker.nativeLinker().defaultLookup();

    // 2. Define CoreGraphics Constants
    private static final int kCGEventLeftMouseDown = 1;
    private static final int kCGEventLeftMouseUp = 2;
    private static final int kCGHIDEventTap = 0;
    private static final int kCGMouseButtonLeft = 0;

    // 3. Struct layout for CGPoint { double x; double y; }
    private static final GroupLayout CGPOINT_LAYOUT = MemoryLayout.structLayout(
            JAVA_DOUBLE.withName("x"),
            JAVA_DOUBLE.withName("y")
    );

    // 4. Shared state for mouse tracking
    private static volatile double mouseX = 0;
    private static volatile double mouseY = 0;
    private static volatile boolean running = false;
    private static volatile long clickCount = 0;

    // 5. Pre-allocated resources for fast clicking
    private static final Arena SHARED_ARENA = Arena.ofAuto();
    private static final MemorySegment CLICK_LOCATION = SHARED_ARENA.allocate(CGPOINT_LAYOUT);
    private static final MemorySegment TRACKING_LOCATION = SHARED_ARENA.allocate(CGPOINT_LAYOUT);

    // 6. Method Handles for Native Functions
    private static final MethodHandle CGEventCreateMouseEvent;
    private static final MethodHandle CGEventPost;
    private static final MethodHandle CFRelease;
    private static final MethodHandle CGEventCreate; // For getting current location
    private static final MethodHandle CGEventGetLocation;

    static {
        // Look up the native symbols in the CoreGraphics framework
        // Note: On macOS, we might need to load the specific framework if defaultLookup fails, 
        // but often these are available globally. If not, use SymbolLookup.libraryLookup().
        SymbolLookup cg = SymbolLookup.libraryLookup("/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics", Arena.global());

        CGEventCreateMouseEvent = LINKER.downcallHandle(
                cg.find("CGEventCreateMouseEvent").get(),
                FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT, CGPOINT_LAYOUT, JAVA_INT)
        );

        CGEventPost = LINKER.downcallHandle(
                cg.find("CGEventPost").get(),
                FunctionDescriptor.ofVoid(JAVA_INT, ADDRESS)
        );

        CFRelease = LINKER.downcallHandle(
                cg.find("CFRelease").get(),
                FunctionDescriptor.ofVoid(ADDRESS)
        );

        CGEventCreate = LINKER.downcallHandle(
                cg.find("CGEventCreate").get(),
                FunctionDescriptor.of(ADDRESS, ADDRESS)
        );

        CGEventGetLocation = LINKER.downcallHandle(
                cg.find("CGEventGetLocation").get(),
                FunctionDescriptor.of(CGPOINT_LAYOUT, ADDRESS)
        );
    }

    /**
     * Updates the shared mouseX/mouseY from current cursor position.
     * Called by the tracking thread.
     */
    private static void updateMousePosition() throws Throwable {
        MemorySegment currentEvent = (MemorySegment) CGEventCreate.invoke(MemorySegment.NULL);
        MemorySegment locStruct = (MemorySegment) CGEventGetLocation.invoke(SHARED_ARENA, currentEvent);
        mouseX = locStruct.get(JAVA_DOUBLE, 0);
        mouseY = locStruct.get(JAVA_DOUBLE, 8);
        CFRelease.invoke(currentEvent);
    }

    /**
     * Performs a fast click at the given coordinates using pre-allocated resources.
     */
    private static void fastClick(double x, double y) throws Throwable {
        clickCount++;
        CLICK_LOCATION.set(JAVA_DOUBLE, 0, x);
        CLICK_LOCATION.set(JAVA_DOUBLE, 8, y);

        MemorySegment mouseDown = (MemorySegment) CGEventCreateMouseEvent.invoke(
                MemorySegment.NULL, kCGEventLeftMouseDown, CLICK_LOCATION, kCGMouseButtonLeft
        );
        MemorySegment mouseUp = (MemorySegment) CGEventCreateMouseEvent.invoke(
                MemorySegment.NULL, kCGEventLeftMouseUp, CLICK_LOCATION, kCGMouseButtonLeft
        );

        CGEventPost.invoke(kCGHIDEventTap, mouseDown);
        CGEventPost.invoke(kCGHIDEventTap, mouseUp);

        CFRelease.invoke(mouseDown);
        CFRelease.invoke(mouseUp);
    }

    /**
     * Starts the auto-clicker with separate tracking and clicking threads.
     */
    public static void startAutoClicker(int clickIntervalMs, int trackingIntervalMs) throws Throwable {
        // Initialize mouse position before starting threads to avoid clicking at (0,0)
        updateMousePosition();
        clickCount = 0;
        running = true;

        // Thread A: Position tracking
        Thread tracker = new Thread(() -> {
            while (running) {
                try {
                    updateMousePosition();
                    Thread.sleep(trackingIntervalMs);
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            }
        }, "MouseTracker");

        // Thread B: Auto-clicking with precise timing
        Thread clicker = new Thread(() -> {
            long intervalNanos = clickIntervalMs * 1_000_000L;
            long nextClickTime = System.nanoTime();
            while (running) {
                try {
                    fastClick(mouseX, mouseY);
                    nextClickTime += intervalNanos;
                    long remaining = nextClickTime - System.nanoTime();

                    // Sleep most of the interval if > 2ms remaining
                    if (remaining > 2_000_000) {
                        Thread.sleep((remaining - 1_000_000) / 1_000_000);
                    }

                    // Busy-wait for precise timing on the final stretch
                    while (System.nanoTime() < nextClickTime && running) {
                        Thread.onSpinWait();
                    }
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            }
        }, "AutoClicker");

        tracker.start();
        clicker.start();
    }

    /**
     * Stops the auto-clicker.
     */
    public static void stopAutoClicker() {
        running = false;
    }

    /**
     * Original single-click method (kept for compatibility).
     */
    public static void click() throws Throwable {
        try (Arena arena = Arena.ofConfined()) {
            // 1. Get current location
            // Pass NULL (MemorySegment.NULL) to CGEventCreate to get current state
            MemorySegment currentEvent = (MemorySegment) CGEventCreate.invoke(MemorySegment.NULL);

            // CGEventGetLocation returns the struct by value - FFM requires a SegmentAllocator as first arg
            MemorySegment locStruct = (MemorySegment) CGEventGetLocation.invoke(arena, currentEvent);
            double x = locStruct.get(JAVA_DOUBLE, 0); // Offset 0 for x
            double y = locStruct.get(JAVA_DOUBLE, 8); // Offset 8 for y (double is 8 bytes)

            // Clean up the temporary event
            CFRelease.invoke(currentEvent);

            // 2. Prepare location struct for the new events
            MemorySegment clickLoc = arena.allocate(CGPOINT_LAYOUT);
            clickLoc.set(JAVA_DOUBLE, 0, x);
            clickLoc.set(JAVA_DOUBLE, 8, y);

            // 3. Create Mouse Down
            MemorySegment mouseDown = (MemorySegment) CGEventCreateMouseEvent.invoke(
                    MemorySegment.NULL, kCGEventLeftMouseDown, clickLoc, kCGMouseButtonLeft
            );

            // 4. Create Mouse Up
            MemorySegment mouseUp = (MemorySegment) CGEventCreateMouseEvent.invoke(
                    MemorySegment.NULL, kCGEventLeftMouseUp, clickLoc, kCGMouseButtonLeft
            );

            // 5. Post Events
            CGEventPost.invoke(kCGHIDEventTap, mouseDown);
            CGEventPost.invoke(kCGHIDEventTap, mouseUp);

            // 6. Release
            CFRelease.invoke(mouseDown);
            CFRelease.invoke(mouseUp);
        }
    }

    public static void main(String[] args) throws Throwable {
        System.out.println("FastClicker - Auto-clicker demo");
        System.out.println("Starting in 2 seconds... Move mouse to target area.");
        System.out.println("Will auto-click every 10ms for 5 seconds, tracking mouse every 2ms.");
        Thread.sleep(2000);

        long start = System.nanoTime();
        startAutoClicker(10, 2);  // 10ms click interval, 2ms tracking interval
        Thread.sleep(5000);       // Run for 5 seconds
        stopAutoClicker();
        long end = System.nanoTime();

        double durationMs = (end - start) / 1_000_000.0;
        double expectedClicks = 5000.0 / 10;  // 5 seconds / 10ms interval
        double actualCps = clickCount / (durationMs / 1000.0);
        System.out.println("Duration: " + durationMs + " ms");
        System.out.println("Clicks: " + clickCount + " (expected ~" + (int)expectedClicks + ")");
        System.out.println("Actual rate: " + String.format("%.1f", actualCps) + " clicks/sec");
    }
}