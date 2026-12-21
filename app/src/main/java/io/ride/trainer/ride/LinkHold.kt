package io.ride.trainer.ride

/**
 * BIKE-16: whether the app should hold its Bluetooth links (bike and heart-rate sensor). It does while it's in
 * the foreground, or while a ride is running or paused; otherwise it lets them go to save battery.
 */
fun holdLinks(foreground: Boolean, status: RideStatus): Boolean =
    foreground || status == RideStatus.Running || status == RideStatus.Paused
