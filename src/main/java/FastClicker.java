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

    // 3. Method Handles for Native Functions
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
                FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT, STRUCT_LAYOUT_CGPoint(), JAVA_INT)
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
                FunctionDescriptor.of(STRUCT_LAYOUT_CGPoint(), ADDRESS)
        );
    }

    // Define the C struct layout for CGPoint { double x; double y; }
    private static GroupLayout STRUCT_LAYOUT_CGPoint() {
        return MemoryLayout.structLayout(
                JAVA_DOUBLE.withName("x"),
                JAVA_DOUBLE.withName("y")
        );
    }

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
            MemorySegment clickLoc = arena.allocate(STRUCT_LAYOUT_CGPoint());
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
        System.out.println("Java 22 FFM Clicker. Move mouse to target. Clicking in 2s...");
        Thread.sleep(2000);

        long start = System.nanoTime();
        click();
        long end = System.nanoTime();

        System.out.println("Click executed in: " + (end - start) / 1_000_000.0 + " ms");
    }
}