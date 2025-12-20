# Click4Ever
Create, run, and save multiple auto clickers on both Mac and Windows

## Features
* Runs on Mac and Windows
* Simulate both mouse clicks and key presses
* Create, run, delete, and save multiple auto clickers, allowing you to simulate left clicks and right clicks together or any other combination of keys and mouse buttons
* Configure random delays
* Activation options:
     * Hold to activate
     * Tap once to activate and tap again to deactivate

## Installation
__macOS__

1. __Download:__ Go to "Releases" on the right and download the Click4Ever.dmg file.
2. __Install:__ Open the file and drag the Click4Ever icon into your Applications folder.
3. __First Launch (Important):__
    * Because this app is not signed by Apple, you must Right-Click (or Control-Click) the app icon and select Open. 
    * Click "Open" in the pop-up dialog. (You only need to do this once). 
4. __Grant Permissions:__
    * The app will open, but it cannot detect your keys or clicks yet. 
    * Go to System Settings > Privacy & Security > Input Monitoring. 
    * Click the + button and add Click4Ever. 
    * Restart the application. It is now ready to use.

## Screenshots
<img src="https://github.com/maseratirex/Click4Ever/assets/88254697/8ac76484-7ac8-4542-9e7a-f61de1517d21" width="400" height="400">
<img src="https://github.com/maseratirex/Click4Ever/assets/88254697/02927d24-2b3f-4681-afdf-2f7b0b5600a8" width="400" height="400">
<img src="https://github.com/maseratirex/Click4Ever/assets/88254697/43c9d8ba-05f1-4a53-828b-8c5bb1811913" width="400" height="400">

## Issues
* On Mac, Java's Robot class, which handles the simulation of mouse clicks and key presses, has a major bug. When the Robot simulates a mouse click (not a key press), the cursor is snapped back to the mouse coordinates of the first click
     * Workaround: if using the auto clicker for a video game, navigate to the game settings and bind the action you want to simulate (for example a left click) to another key. Then have the auto clicker simulate pressing that key

## Acknowledgments
* **JNativeHook:** Global keyboard and mouse listeners for Java.
* **FlatLaf:** Flat Look and Feel for the GUI.
* **Duke Mascot:** The application icon is based on the Java "Duke" mascot, originally created by Joe Palrang and open-sourced by Sun Microsystems.
