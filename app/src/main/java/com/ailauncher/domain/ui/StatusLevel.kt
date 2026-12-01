package com.ailauncher.domain.ui

/**
 * TECH_UI (1.15): what a reading or a feature's state means. The design system gives each level
 * one colour, so colour always says something real. [severity] sorts the worst first.
 */
enum class StatusLevel(val severity: Int) {
    PROBLEM(0),
    WARNING(1),
    GOOD(2),
    NEUTRAL(3),
    OFF(4),
}
