# Jensen DSP Amp for Android v0.4.1 diagnostic build

This debug-only companion adds opt-in local capture for this app's GATT operations. Logs include raw and parsed JLBT traffic, are bounded to 512 KiB, omit Bluetooth addresses by default, and are exported only when the user explicitly shares or saves them. It is not a passive BLE sniffer and cannot capture traffic from Bluetooth LE Explorer or another app.

The standard v0.4 release remains unchanged. This APK installs as an update to v0.4 installations signed with the same debug key. See [diagnostic build instructions](diagnostic-build-v0.4.1.md) for privacy, operation, and validation details.
