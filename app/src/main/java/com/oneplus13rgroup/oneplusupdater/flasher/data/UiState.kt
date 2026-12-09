package com.oneplus13rgroup.oneplusupdater.flasher.data

enum class Phase { Idle, Running, Done, Failed }

data class Ui(
    val phase: Phase = Phase.Idle,
    val message: String = "",
    val progress: Float? = null,
    val resultPath: String? = null,
    /** Which of the 5 rows on the build page is running (0..4). 5: all done. */
    val step: Int = 0,
    /** true if the OTA was picked from the device (the first step shows "preparing" instead of "downloading"). */
    val fromFile: Boolean = false,
    /** true: a real build (progress page opens). false: side tasks like scan/extract (small strip). */
    val isBuild: Boolean = false,
) {
    val busy get() = phase == Phase.Running
}
