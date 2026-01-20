# FastClicker

A high-performance mouse auto-clicker for macOS using Java's Foreign Function & Memory (FFM) API to call CoreGraphics directly.

## Requirements

- Java 25+
- macOS

## Build & Run

```bash
# Compile
javac -d target/classes src/main/java/FastClicker.java

# Run
java --enable-native-access=ALL-UNNAMED -cp target/classes FastClicker
```

## What to Expect

The demo starts a 5-second auto-clicker session:
- Clicks every 10ms (100 clicks/sec) wherever your mouse cursor is
- Tracks mouse position every 2ms in a separate thread
- Uses hybrid timing (sleep + busy-wait) for precise intervals

```
FastClicker - Auto-clicker demo
Starting in 2 seconds... Move mouse to target area.
Will auto-click every 10ms for 5 seconds, tracking mouse every 2ms.
Duration: 5035.370334 ms
Clicks: 501 (expected ~500)
Actual rate: 99.5 clicks/sec
```

## API Usage

```java
// Start auto-clicking (10ms between clicks, 2ms position tracking)
FastClicker.startAutoClicker(10, 2);

// Stop auto-clicking
FastClicker.stopAutoClicker();

// Single click at current mouse position
FastClicker.click();
```

## Architecture

Two-threaded design for consistent timing:
- **MouseTracker thread**: Polls cursor position and updates shared volatile coordinates
- **AutoClicker thread**: Reads cached position and clicks using pre-allocated FFM resources

Timing uses a hybrid approach: sleeps for most of the interval, then busy-waits the final ~1-2ms for precision.
