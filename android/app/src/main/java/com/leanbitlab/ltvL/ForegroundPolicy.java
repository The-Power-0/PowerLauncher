package com.omeda.arc;

/** Main-thread lifecycle gate. Every signal must permit work; no single callback
 * can restart a decoder while another signal still says Home is covered. */
final class ForegroundPolicy {
    boolean resumed, focused;
    // On pre-Android 10 there is no top-resumed callback.
    boolean top=true, interactive=true;
    boolean allowsWork(){return resumed&&focused&&top&&interactive;}
}
