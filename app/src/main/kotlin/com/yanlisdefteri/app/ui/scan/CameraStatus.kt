package com.yanlisdefteri.app.ui.scan

enum class CameraStatus { REQUESTING, DENIED, BLOCKED, NO_CAMERA, FAILED, READY }

/** İzin penceresi kapandığında; bir daha sorulamıyorsa yalnız ayarlardan açılır. */
internal fun statusAfterRequest(
    granted: Boolean,
    canAskAgain: Boolean,
): CameraStatus =
    when {
        granted -> CameraStatus.READY
        canAskAgain -> CameraStatus.DENIED
        else -> CameraStatus.BLOCKED
    }

/** Ayarlardan dönüşte izin yeniden okunur. */
internal fun statusOnResume(
    current: CameraStatus,
    granted: Boolean,
): CameraStatus =
    when {
        granted -> CameraStatus.READY
        current == CameraStatus.READY -> CameraStatus.DENIED
        else -> current
    }
