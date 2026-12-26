package com.yanlisdefteri.app

import android.app.Application
import com.yanlisdefteri.app.review.DataReviewGateway
import com.yanlisdefteri.app.review.DataReviewSettingsGateway
import com.yanlisdefteri.app.review.ReviewGateway
import com.yanlisdefteri.app.review.ReviewSettingsGateway
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import java.time.Clock

class YanlisDefteriApplication :
    Application(),
    ReviewDependencies {
    val container: AppContainer by lazy { AppContainer(this) }

    override val clock: Clock get() = container.clock

    override val reviewGateway: ReviewGateway by lazy {
        DataReviewGateway(container.data, container.curriculum, container.clock, getString(R.string.review_no_topic))
    }

    override val reviewSettingsGateway: ReviewSettingsGateway by lazy { DataReviewSettingsGateway(container.data.settings) }
}
