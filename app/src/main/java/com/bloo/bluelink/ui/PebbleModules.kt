package com.bloo.bluelink.ui

/**
 * The built-in pebble registrations. Each entry is the branch that used to live in SinglePebble's
 * `when`, moved here so a section is a declaration ("the AI pebble goes here") rather than a case
 * buried in a growing switch.
 */
internal fun registerCorePebbles() {
    PebbleRegistry.register("diagnostics") { ctx ->
        val diagnosticsState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.statuses[ctx.v.vin], s.hasBattery(ctx.v), s.isPebbleExpanded(ctx.v.vin, "diagnostics"))
        }
        DiagnosticsPebble(ctx.v, ctx.status, diagnosticsState, ctx.vm, ctx.modifier)
    }
    PebbleRegistry.register("ai") { ctx ->
        val aiState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.isPebbleExpanded(ctx.v.vin, "ai"))
        }
        AiPebble(ctx.v, aiState, ctx.vm, ctx.modifier)
    }
}
