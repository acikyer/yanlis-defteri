package com.yanlisdefteri.app.e2e.display

import com.yanlisdefteri.app.e2e.CorruptNoticeE2eTest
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
import com.yanlisdefteri.app.flow.correction.CropAuditTest
import com.yanlisdefteri.app.flow.correction.EditAuditTest
import com.yanlisdefteri.app.flow.correction.ResultsAuditTest
import com.yanlisdefteri.app.testing.seed.Seed
import com.yanlisdefteri.app.testing.seed.Seeded
import com.yanlisdefteri.app.ui.camera.CameraAuditTest
import com.yanlisdefteri.app.ui.gallery.GalleryAuditTest
import com.yanlisdefteri.app.ui.pdf.PdfAuditTest
import com.yanlisdefteri.app.ui.queue.OfflineQueueAuditTest
import com.yanlisdefteri.app.ui.queue.QueueAuditTest
import com.yanlisdefteri.app.ui.settings.BackupDialogAuditTest
import com.yanlisdefteri.app.ui.share.SharedPhotosAuditTest
import org.robolectric.annotation.Config

// Ekran denetimleri 360x640 dp koyu tema ile yeniden koşar: her düğme kaydırılarak erişilir ve en az 48 dp olmalıdır.

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkQueueAuditTest : QueueAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkOfflineQueueAuditTest : OfflineQueueAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkSharedPhotosAuditTest : SharedPhotosAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkGalleryAuditTest : GalleryAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkCameraAuditTest : CameraAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkPdfAuditTest : PdfAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkScreenAuditE2eTest : ScreenAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkHomeAuditTest : HomeAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkOverlayAuditTest : OverlayAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkOverlayAuditE2eTest : OverlayAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkTopicsAuditE2eTest : TopicsAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkReviewAuditE2eTest : ReviewAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkPaperAuditE2eTest : PaperAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkInfoAuditTest : InfoAuditTest()

@Config(
    qualifiers = "w360dp-h640dp-night-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class DarkResultsAuditTest : ResultsAuditTest()

@Config(
    qualifiers = "w360dp-h640dp-night-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class DarkCropAuditTest : CropAuditTest()

@Config(
    qualifiers = "w360dp-h640dp-night-xhdpi",
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class DarkEditAuditTest : EditAuditTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
@Seeded(Seed.EMPTY) // Sınıf notu kalıtılmaz.
class DarkSettingsScreensE2eTest : SettingsScreensE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkReviewGoalE2eTest : ReviewGoalE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkCorruptNoticeE2eTest : CorruptNoticeE2eTest()

@Config(qualifiers = "w360dp-h640dp-night-xhdpi")
class DarkBackupDialogAuditTest : BackupDialogAuditTest()
