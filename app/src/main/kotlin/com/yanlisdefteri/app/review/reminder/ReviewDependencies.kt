package com.yanlisdefteri.app.review.reminder

import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewSettingsGateway

/** Application sınıfı uygular; WorkManager işçiyi kendisi kurduğu için bağımlılıklar buradan alınır. */
interface ReviewDependencies {
    val reviewGateway: ReviewGateway
    val reviewSettingsGateway: ReviewSettingsGateway
}
