# PowerLauncher 0.9.9 Beta

Fire TV resource management and installation-pressure optimization.
- Automatic Lite / 4K Plus / standard profiles with reduced artwork budgets and a smaller Lite compressed-video buffer target.
- Lower priority for discretionary layout, artwork, Watch Next and diagnostic workers; Media3 and UI priorities unchanged.
- Coalesce package notifications into a seven-second quiet period, preserve visible artwork and pause new artwork work and Watch Next queries during resource pressure.
- Avoid immediate artwork cache refill after Android memory trim. Discard in-flight results invalidated by trim; resume automatically.
- Retain all 0.9.8 watchdog and decoder recovery behavior.

Existing PowerBackdrop versions and prepared files remain compatible. Physical Fire TV benchmarks remain pending.
