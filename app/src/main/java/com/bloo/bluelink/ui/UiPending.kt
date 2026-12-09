package com.bloo.bluelink.ui

/** "vin:action" membership, the one rule the pending and awaiting-car sets have. */
internal fun Set<String>.isPending(vin: String, action: String): Boolean = "$vin:$action" in this

internal fun Set<String>.isAwaitingCar(vin: String, action: String): Boolean = "$vin:$action" in this

/** A shortcut id is "cmd_vin"; a null set means "never customised", so everything is on. */
internal fun Set<String>?.isShortcutEnabled(vin: String, cmd: String): Boolean = this?.contains("${cmd}_$vin") ?: true
