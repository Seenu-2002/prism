package dev.seenu.prism.ui.charts.pie

/**
 * Compile-time constants for [PrismPieChart] behaviour.
 */
internal object PieChartDefaults {
    /** Starting angle in degrees. `-90f` places the first slice at 12 o'clock. */
    const val START_ANGLE_DEG = -90f

    /**
     * Outward offset in pixels applied to the selected slice arc.
     * Gives a "pop-out" visual feedback for the active slice.
     */
    const val SELECTED_SLICE_OFFSET_PX = 10f
}
