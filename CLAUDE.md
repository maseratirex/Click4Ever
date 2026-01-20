# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
mvn clean compile      # Compile the project
mvn clean package      # Build JAR (target/FastClicker-1.0-SNAPSHOT.jar)
mvn clean install      # Build and install to local Maven repository
```

## Running the Application

```bash
java --enable-native-access=ALL-UNNAMED -cp target/classes FastClicker
```

Requires Java 25+ and macOS (uses CoreGraphics framework).

Note: `--enable-native-access=ALL-UNNAMED` is required for FFM native calls.

## Architecture

FastClicker is a single-file Java application that performs mouse automation on macOS using the Foreign Function & Memory (FFM) API to call CoreGraphics native functions directly.

**Key technical details:**
- Uses `java.lang.foreign.*` APIs (Linker, SymbolLookup, MethodHandle, Arena)
- Loads CoreGraphics framework via `SymbolLookup.libraryLookup()`
- Defines native method handles for: `CGEventCreateMouseEvent`, `CGEventPost`, `CFRelease`, `CGEventCreate`, `CGEventGetLocation`
- Custom `CGPoint` struct layout (two doubles: x, y)
- Memory managed via confined Arena with explicit CFRelease for CoreGraphics objects

**The `click()` function:**
1. Gets current mouse position via `CGEventCreate` + `CGEventGetLocation`
2. Creates mouse down/up events at that position
3. Posts events to system via `CGEventPost`
4. Releases allocated CoreGraphics objects
