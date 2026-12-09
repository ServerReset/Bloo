package com.bloo.bluelink.ui

/** "vin:action" membership, the one rule the pending and awaiting-car sets have. */
internal fun Set<String>.isPending(vin: String, action: String): Boolean = "$vin:$action" in this

internal fun Set<String>.isAwaitingCar(vin: String, action: String): Boolean = "$vin:$action" in this
