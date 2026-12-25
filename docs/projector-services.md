# Projector services

Notes from getting Screen Align to work on firmware with Android 11. Other models may differ.

`com.fengmi.platform` hands out its services through the content provider `content://com.fengmi.binder.service/binder`. The service name goes in the selection arguments. The binder comes back in the cursor extras under `binder`, inside a parcelable named `fengmi.hardware.BinderCursor$BinderParcelable`.

## KeystoneService

Needs `fengmi.permission.MANAGE_PROJECTOR`, which any app can request.

- Always transfers eight points. In 4-point mode only the first four are used (top left, top right, bottom left, bottom right). When reading, the rest is uninitialised memory.
- **Reads and writes use different coordinates.** Reading returns each corner's inward distance from its own screen corner. Writing expects absolute positions on a 1920 × 1080 screen. A top right corner that reads as `(2, 1)` must be written as `(1918, 1)`.
- Writing reports success even when the driver refuses the shape, so read the value back.
- A failed read returns zeros. Zeros are only real when `isKeystoneReset` is true.
- The driver stores accepted corners itself; they were still in place after a restart.
- The driver refuses extreme shapes, for example corner angles outside 45-135°.

## MotorService

- State is a step count and an end-sensor flag. The count is only comparable after moving to the end sensor.
- After touching the end sensor the motor backs off by itself and resets the count to 0. It refuses new commands until that is done, so wait and try again.
- Screen Align stays between steps -100 and 600.

## Screensaver process

Android 11 appears to open a `DreamService` window in the app's default process. Giving only the screensaver its own `android:process` kept it from showing. In Audio Only the default process belongs to the screensaver, and the button service has its own.
