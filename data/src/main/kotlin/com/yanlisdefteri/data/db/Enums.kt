package com.yanlisdefteri.data.db

enum class PhotoSource { CAMERA, GALLERY, PDF, SHARE }

enum class PhotoState { QUEUED, PROCESSING, DONE, RETAKE, FAILED }

enum class ProcessingStep {
    WAITING,
    MEASURING,
    ANALYZING,
    CROPPING,
    STRAIGHTENING,
    SHADOW,
    SHARPENING,
    CHECKING,
    SAVING,
}

enum class QuestionStatus { DRAFT, SAVED }

enum class TagState { PENDING, DONE, OFF, FAILED }

enum class DuplicateDecision { KEEP_BOTH }

enum class ReviewSource { CARD, EXAM, QR }

enum class ExamState { RUNNING, MARKING, DONE }
