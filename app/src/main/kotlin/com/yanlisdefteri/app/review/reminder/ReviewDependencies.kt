package com.yanlisdefteri.app.review.reminder

import com.yanlisdefteri.app.SystemZoneClock
import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewSettingsGateway
import java.time.Clock

/** Application sınıfı uygular; WorkManager işçiyi kendisi kurduğu için bağımlılıklar buradan alınır. */
interface ReviewDependencies {
    val reviewGateway: ReviewGateway
    val reviewSettingsGateway: ReviewSettingsGateway
    val clock: Clock get() = SystemZoneClock()
}
