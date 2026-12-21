package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect

// The design-system vocabulary the button system is built on, shared with the watch: label icons, the
// in-flight glyph spin, and the three motion durations.

// The motion durations are in BlooMotion.kt, with every other timing the apps use.

object AppIcons {
  // Icons.Filled.X, not a bare `X`: these are extension properties, and a bare name would resolve
  // to this very property (self-referencing initializer).
  val Settings = Icons.Filled.Settings
  val Lock = Icons.Filled.Lock
  val Bolt = Icons.Filled.Bolt
  val Close = Icons.Filled.Close
  val ArrowForward = Icons.AutoMirrored.Filled.ArrowForward
  val Search = Icons.Filled.Search
  val Check = Icons.Filled.Check
  val Backspace = Icons.AutoMirrored.Filled.Backspace
  val CheckCircle = Icons.Filled.CheckCircle
  val Info = Icons.Filled.Info
  val Language = Icons.Filled.Language
  val Fuel = Icons.Filled.LocalGasStation
  val DirectionsCar = Icons.Filled.DirectionsCar
  val AutoAwesome = Icons.Filled.AutoAwesome
  val Warning = Icons.Filled.Warning
  val Fullscreen = Icons.Filled.Fullscreen
  val FullscreenExit = Icons.Filled.FullscreenExit
  // The watch's glyphs too, so the one vocabulary names them all (the phone and the watch draw the same icon for the same thing).
  val Climate = Icons.Filled.AcUnit
  val SmartClimate = Icons.Filled.AutoMode
  val Thermostat = Icons.Filled.Thermostat
  val Refresh = Icons.Filled.Refresh
  // A light bulb, not a lightning bolt: the bolt means charging everywhere else in the app.
  val Flash = Icons.Filled.Lightbulb
  val LockOpen = Icons.Filled.LockOpen
  val Notifications = Icons.Filled.Notifications
  val Tune = Icons.Filled.Tune
  val Add = Icons.Filled.Add
  val BatteryFull = Icons.Filled.BatteryFull
  val BatteryAlert = Icons.Filled.BatteryAlert
  val Download = Icons.Filled.Download
  val SystemUpdate = Icons.Filled.SystemUpdate
  val Build = Icons.Filled.Build
  val Watch = Icons.Filled.Watch
  val PhoneAndroid = Icons.Filled.PhoneAndroid
}

@Composable
fun rememberSpinAngle(spinning: Boolean): Animatable<Float, AnimationVector1D> {
    val angle = androidx.compose.runtime.remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            angle.animateTo(angle.value + 360f, androidx.compose.animation.core.tween(MotionSpinStart, easing = FastOutLinearInEasing))
            while (true) {
                angle.animateTo(angle.value + 360f, androidx.compose.animation.core.tween(MotionSpin, easing = LinearEasing))
            }
        } else if (angle.value != 0f) {
            val target = kotlin.math.ceil(angle.value / 360f) * 360f
            angle.animateTo(target, androidx.compose.animation.core.tween(MotionSpinSettle, easing = LinearOutSlowInEasing))
            angle.snapTo(0f)
        }
    }
    return angle
}
