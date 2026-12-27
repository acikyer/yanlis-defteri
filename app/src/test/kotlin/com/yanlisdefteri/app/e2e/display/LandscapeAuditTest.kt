package com.yanlisdefteri.app.e2e.display

import com.yanlisdefteri.app.e2e.HomeAuditTest
import com.yanlisdefteri.app.e2e.OverlayAuditE2eTest
import com.yanlisdefteri.app.e2e.OverlayAuditTest
import com.yanlisdefteri.app.e2e.ReviewGoalE2eTest
import com.yanlisdefteri.app.e2e.ScreenAuditE2eTest
import com.yanlisdefteri.app.e2e.SettingsScreensE2eTest
import com.yanlisdefteri.app.e2e.correction.InfoAuditTest
import com.yanlisdefteri.app.e2e.paper.PaperAuditE2eTest
import com.yanlisdefteri.app.e2e.review.ReviewAuditE2eTest
import com.yanlisdefteri.app.e2e.topics.TopicsAuditE2eTest
import com.yanlisdefteri.app.flow.ShadowOpenCvLoader
import com.yanlisdefteri.app.flow.ShadowOpenCvUtils
import com.yanlisdefteri.app.flow.correction.EditAuditTest
import com.yanlisdefteri.app.flow.correction.ResultsAuditTest
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.ui.camera.CameraAuditTest
import com.yanlisdefteri.app.ui.gallery.GalleryAuditTest
import com.yanlisdefteri.app.ui.pdf.PdfAuditTest
import com.yanlisdefteri.app.ui.queue.OfflineQueueAuditTest
import com.yanlisdefteri.app.ui.queue.QueueAuditBase
import com.yanlisdefteri.app.ui.share.SharedPhotosAuditTest
import org.robolectric.annotation.Config

// Ekran denetimleri 360x640 dp ekranın yan hali ile yeniden koşar: her düğme kaydırılarak erişilir ve en az 48 dp olmalıdır.

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeOfflineQueueAuditTest : OfflineQueueAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeSharedPhotosAuditTest : SharedPhotosAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeCameraAuditTest : CameraAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapePdfAuditTest : PdfAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeHomeAuditTest : HomeAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeOverlayAuditTest : OverlayAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeTopicsAuditE2eTest : TopicsAuditE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeReviewAuditE2eTest : ReviewAuditE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeInfoAuditTest : InfoAuditTest()

@Config(
    qualifiers = "w640dp-h360dp-land-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class LandscapeResultsAuditTest : ResultsAuditTest()

@Config(
    qualifiers = "w640dp-h360dp-land-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class LandscapeEditAuditTest : EditAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
@Seeded(Seed.EMPTY) // Sınıf notu kalıtılmaz.
class LandscapeSettingsScreensE2eTest : SettingsScreensE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeReviewGoalE2eTest : ReviewGoalE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeQueueAuditTest : QueueAuditBase() // unsavedStrip açık hata: düğme 224x20 dp.

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeGalleryAuditTest : GalleryAuditTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeScreenAuditE2eTest : ScreenAuditE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapeOverlayAuditE2eTest : OverlayAuditE2eTest()

@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
class LandscapePaperAuditE2eTest : PaperAuditE2eTest()
