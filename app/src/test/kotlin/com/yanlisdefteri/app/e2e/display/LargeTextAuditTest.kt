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

// Ekran denetimleri 360x640 dp ve %200 yazı ile yeniden koşar: her düğme kaydırılarak erişilir ve en az 48 dp olmalıdır.

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextQueueAuditTest : QueueAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextOfflineQueueAuditTest : OfflineQueueAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextSharedPhotosAuditTest : SharedPhotosAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextGalleryAuditTest : GalleryAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextCameraAuditTest : CameraAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextPdfAuditTest : PdfAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextHomeAuditTest : HomeAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextOverlayAuditTest : OverlayAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextOverlayAuditE2eTest : OverlayAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextTopicsAuditE2eTest : TopicsAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextReviewAuditE2eTest : ReviewAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextPaperAuditE2eTest : PaperAuditE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextInfoAuditTest : InfoAuditTest()

@Config(
    qualifiers = "w360dp-h640dp-xhdpi",
    fontScale = 2.0f,
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class LargeTextEditAuditTest : EditAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
@Seeded(Seed.EMPTY) // Sınıf notu kalıtılmaz.
class LargeTextSettingsScreensE2eTest : SettingsScreensE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextReviewGoalE2eTest : ReviewGoalE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextScreenAuditE2eTest : ScreenAuditE2eTest()

@Config(
    qualifiers = "w360dp-h640dp-xhdpi",
    fontScale = 2.0f,
    instrumentedPackages = ["org.opencv.android"],
    shadows = [ShadowOpenCvLoader::class, ShadowOpenCvUtils::class],
)
class LargeTextResultsAuditTest : ResultsAuditTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextCorruptNoticeE2eTest : CorruptNoticeE2eTest()

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
class LargeTextBackupDialogAuditTest : BackupDialogAuditTest()
