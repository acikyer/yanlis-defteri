package com.yanlisdefteri.app.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/** Yollar tasarım çizimlerindeki 24x24 çizgi simgelerdir. */
object AppIcons {
    val List: ImageVector by lazy { strokeIcon("List", "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01") }
    val Filter: ImageVector by lazy { strokeIcon("Filter", "M4 6h16M7 12h10M10 18h4") }
    val Offline: ImageVector by lazy {
        strokeIcon(
            "Offline",
            "M4 9a12 12 0 0 1 4-2.4M12 5.5a12 12 0 0 1 8 3.5M7 13a7 7 0 0 1 3-1.7M15 11.8a7 7" +
                " 0 0 1 2 1.2M12 18h.01M4 4l16 16",
        )
    }
    val Tag: ImageVector by lazy { strokeIcon("Tag", "M4 4h8l8 8-8 8-8-8zM7.3 8.5a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0z") }
    val Minus: ImageVector by lazy { strokeIcon("Minus", "M5 12h14") }
    val Calendar: ImageVector by lazy {
        strokeIcon(
            "Calendar",
            "M6 6h12a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2zM" +
                "4 11h16M8 3v5M16 3v5",
        )
    }
    val Camera: ImageVector by lazy {
        strokeIcon(
            "Camera",
            "M4 8h3l2-3h6l2 3h3v11H4zM8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z",
        )
    }
    val Picture: ImageVector by lazy {
        strokeIcon(
            "Picture",
            "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2zM" +
                "4 16l5-5 4 4 2-2 5 5M14.2 8.5a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0z",
        )
    }
    val Home: ImageVector by lazy { strokeIcon("Home", "M4 11l8-7 8 7v9h-5v-6H9v6H4z") }
    val Book: ImageVector by lazy { strokeIcon("Book", "M5 4h13v16H7a2 2 0 0 1-2-2zM5 18a2 2 0 0 1 2-2h11M9 8h5") }
    val Topics: ImageVector by lazy {
        strokeIcon(
            "Topics",
            "M5 4h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1zM14 4" +
                "h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1zM5 13h5a1" +
                " 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1zM14 13h5a1 1 " +
                "0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        )
    }
    val Page: ImageVector by lazy { strokeIcon("Page", "M6 3h9l4 4v14H6zM9 11h7M9 15h7") }
    val Plus: ImageVector by lazy { strokeIcon("Plus", "M12 5v14M5 12h14") }
    val Settings: ImageVector by lazy {
        strokeIcon(
            "Settings",
            "M4 7h9M17 7h3M4 17h3M11 17h9M13 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0zM7 17a2 2 0 1 0 4" +
                " 0a2 2 0 1 0 -4 0z",
        )
    }
    val Back: ImageVector by lazy { strokeIcon("Back", "M15 5l-7 7 7 7") }
    val Next: ImageVector by lazy { strokeIcon("Next", "M9 5l7 7-7 7") }
    val Check: ImageVector by lazy { strokeIcon("Check", "M5 12.5l4.5 4.5L19 7") }
    val Close: ImageVector by lazy { strokeIcon("Close", "M6 6l12 12M18 6L6 18") }
    val Share: ImageVector by lazy {
        strokeIcon(
            "Share",
            "M15.5 5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM3.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0" +
                " 1 0 -5 0zM15.5 19a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0zM8.2 10.8l7.6-4.5M8.2 13" +
                ".2l7.6 4.5",
        )
    }
    val Print: ImageVector by lazy { strokeIcon("Print", "M7 9V4h10v5M7 17H4V9h16v8h-3M7 14h10v6H7z") }
    val Crop: ImageVector by lazy { strokeIcon("Crop", "M7 3v14h14M3 7h14v14") }
    val Rotate: ImageVector by lazy { strokeIcon("Rotate", "M5 12a7 7 0 1 0 2-5M4 4v4h4") }
    val Brightness: ImageVector by lazy {
        strokeIcon(
            "Brightness",
            "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6L7 7M17" +
                " 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4-1.4",
        )
    }
    val Sharpen: ImageVector by lazy { strokeIcon("Sharpen", "M12 4l8 15H4zM12 4v15") }
    val Pen: ImageVector by lazy { strokeIcon("Pen", "M4 20l1-4L16 5l3 3L8 19z") }
    val Search: ImageVector by lazy { strokeIcon("Search", "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0zM16 16l4 4") }
    val Bell: ImageVector by lazy { strokeIcon("Bell", "M6 17V11a6 6 0 0 1 12 0v6l1.5 1.5h-15zM10 21h4") }
    val Clock: ImageVector by lazy { strokeIcon("Clock", "M4 12a8 8 0 1 0 16 0a8 8 0 1 0 -16 0zM12 7.5V12l3 2") }
    val AskTeacher: ImageVector by lazy { strokeIcon("AskTeacher", "M5 5h14v10h-8l-4 4v-4H5z") }
    val QrCode: ImageVector by lazy {
        strokeIcon("QrCode", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2h-2zM18 18h2v2h-2zM18 14h2M14 18v2")
    }
    val Cards: ImageVector by lazy {
        strokeIcon(
            "Cards",
            "M9 7h8a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-9a2 2 0 0 1 2 -2zM4 16" +
                "V6a2 2 0 0 1 2-2h9",
        )
    }
    val DragHandle: ImageVector by lazy { strokeIcon("DragHandle", "M5 9h14M5 15h14") }
    val Key: ImageVector by lazy { strokeIcon("Key", "M4 14a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM11 11l8-8M16 6l3 3") }
    val Download: ImageVector by lazy { strokeIcon("Download", "M12 4v11M7 10.5l5 5 5-5M5 20h14") }
    val Chart: ImageVector by lazy { strokeIcon("Chart", "M5 20V11M12 20V4M19 20v-6") }
    val Flash: ImageVector by lazy { strokeIcon("Flash", "M13 3L6 13h5l-1 8 7-11h-5z") }
    val Undo: ImageVector by lazy { strokeIcon("Undo", "M8 5L4 9l4 4M4 9h10a5 5 0 0 1 0 10h-3") }

    val all: List<ImageVector>
        get() =
            listOf(
                List,
                Filter,
                Offline,
                Tag,
                Minus,
                Calendar,
                Camera,
                Picture,
                Home,
                Book,
                Topics,
                Page,
                Plus,
                Settings,
                Back,
                Next,
                Check,
                Close,
                Share,
                Print,
                Crop,
                Rotate,
                Brightness,
                Sharpen,
                Pen,
                Search,
                Bell,
                Clock,
                AskTeacher,
                QrCode,
                Cards,
                DragHandle,
                Key,
                Download,
                Chart,
                Flash,
                Undo,
            )
}
