package com.yanlisdefteri.app.processing

import android.content.Context
import androidx.work.WorkManager
import com.yanlisdefteri.app.processing.editor.ImagingPhotoEditor
import com.yanlisdefteri.app.processing.editor.QuestionImageWriter
import com.yanlisdefteri.app.processing.editor.QuestionJpegReader
import com.yanlisdefteri.app.processing.intake.ImportService
import com.yanlisdefteri.app.processing.notification.ProcessingNotifications
import com.yanlisdefteri.app.processing.vision.AiVisionAssistant
import com.yanlisdefteri.app.processing.work.ProcessingGate
import com.yanlisdefteri.app.processing.work.ProcessingScheduler
import com.yanlisdefteri.app.processing.work.SchedulerProcessingGate
import com.yanlisdefteri.app.processing.work.WorkerDependencies
import com.yanlisdefteri.app.processing.work.WorkerLocks
import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.data.DataContainer
import com.yanlisdefteri.imaging.ImagingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** İşlem hattının elle kurulumu; [imaging] ilk kullanımda OpenCV'yi yükler. */
class ProcessingContainer(
    private val context: Context,
    private val data: DataContainer,
    private val imaging: () -> ImagingEngine,
    private val curriculum: Flow<Curriculum>,
    private val allowInsecureLocalhost: Boolean,
) {
    private val locks = WorkerLocks()
    private val labelProblems: LabelProblemStore = PreferencesLabelProblemStore(context)

    val labelProblem: Flow<LabelProblem?> get() = labelProblems.latest

    val editor: PhotoEditor by lazy { ImagingPhotoEditor(imaging(), data.files, Dispatchers.Default) }

    val vision: VisionAssistant by lazy { AiVisionAssistant(data.settings, curriculum::first, allowInsecureLocalhost) }

    val scheduler: ProcessingScheduler by lazy {
        ProcessingScheduler({ WorkManager.getInstance(context) }, data.photoQueue, data.questions)
    }

    val gate: ProcessingGate by lazy { SchedulerProcessingGate(scheduler, locks) }

    val importService: ImportService by lazy {
        ImportService(context.contentResolver, data.files, data.photoQueue, scheduler, Dispatchers.IO)
    }

    val notifications: ProcessingNotifications by lazy { ProcessingNotifications(context) }

    val imageWriter: QuestionImageWriter by lazy { QuestionImageWriter(imaging(), data.files) }

    /** Eski ayardan kalan sorun yeni bağlantıya yazılmaz. */
    suspend fun onConnectionChanged() {
        labelProblems.clear()
        scheduler.startLabeling()
    }

    val workerDependencies: WorkerDependencies by lazy {
        val engine = imaging()
        val steps =
            ProcessingSteps(data.photoQueue, data.questions, data.files, editor, vision, labelProblems, engine::similarity)
        WorkerDependencies(
            batches = data.photoQueue,
            questions = data.questions,
            queueRunner = QueueRunner(steps),
            labelRunner =
                LabelRunner(
                    data.questions,
                    vision,
                    PreferencesLabelCursor(context),
                    labelProblems,
                    QuestionJpegReader(data.files)::read,
                ),
            notifications = notifications,
            scheduler = scheduler,
            removeOrphanFiles = data::removeOrphanFiles,
            locks = locks,
        )
    }
}
