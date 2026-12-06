package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object FgIcons {
    private val fill = SolidColor(Color.Black)

    private inline fun vec(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply(block).build()

    val AutoAwesome: ImageVector by lazy {
        vec("FgIcons.AutoAwesome") {
            path(fill = fill) {
                moveTo(19f, 9f); lineTo(20.25f, 6.25f); lineTo(23f, 5f); lineTo(20.25f, 3.75f)
                lineTo(19f, 1f); lineTo(17.75f, 3.75f); lineTo(15f, 5f); lineTo(17.75f, 6.25f); close()
                moveTo(11.5f, 9.5f); lineTo(9f, 4f); lineTo(6.5f, 9.5f); lineTo(1f, 12f)
                lineTo(6.5f, 14.5f); lineTo(9f, 20f); lineTo(11.5f, 14.5f); lineTo(17f, 12f); close()
                moveTo(19f, 15f); lineTo(17.75f, 17.75f); lineTo(15f, 19f); lineTo(17.75f, 20.25f)
                lineTo(19f, 23f); lineTo(20.25f, 20.25f); lineTo(23f, 19f); lineTo(20.25f, 17.75f); close()
            }
        }
    }

    val BarChart: ImageVector by lazy {
        vec("FgIcons.BarChart") {
            path(fill = fill) {
                moveTo(4f, 9f); horizontalLineTo(8f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(10f, 4f); horizontalLineTo(14f); verticalLineTo(20f); horizontalLineTo(10f); close()
                moveTo(16f, 13f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(16f); close()
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        vec("FgIcons.Bookmark") {
            path(fill = fill) {
                moveTo(17f, 3f); horizontalLineTo(7f); reflectiveCurveTo(5f, 3.9f, 5f, 5f)
                verticalLineTo(21f); lineTo(12f, 18f); lineTo(19f, 21f); verticalLineTo(5f)
                curveTo(19f, 3.9f, 18.1f, 3f, 17f, 3f); close()
            }
        }
    }

    val BookmarkBorder: ImageVector by lazy {
        vec("FgIcons.BookmarkBorder") {
            path(fill = fill) {
                moveTo(17f, 3f); horizontalLineTo(7f); curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
                verticalLineTo(21f); lineTo(12f, 18f); lineTo(19f, 21f); verticalLineTo(5f)
                curveTo(19f, 3.9f, 18.1f, 3f, 17f, 3f); close()
                moveTo(17f, 18f); lineTo(12f, 15.82f); lineTo(7f, 18f); verticalLineTo(5f)
                horizontalLineTo(17f); verticalLineTo(18f); close()
            }
        }
    }

    val BookmarkRemove: ImageVector by lazy {
        vec("FgIcons.BookmarkRemove") {
            path(fill = fill) {
                moveTo(21f, 7f); horizontalLineTo(15f); verticalLineTo(5f); horizontalLineTo(21f); close()
                moveTo(17f, 10.9f); lineTo(17f, 18f); lineTo(12f, 15.82f); lineTo(7f, 18f)
                verticalLineTo(5f); horizontalLineTo(13f); verticalLineTo(3f); horizontalLineTo(7f)
                curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f); verticalLineTo(21f); lineTo(12f, 18f)
                lineTo(19f, 21f); verticalLineTo(10.9f); close()
            }
        }
    }

    val CalendarMonth: ImageVector by lazy {
        vec("FgIcons.CalendarMonth") {
            path(fill = fill) {
                moveTo(19f, 4f); horizontalLineTo(18f); verticalLineTo(2f); horizontalLineTo(16f); verticalLineTo(4f)
                horizontalLineTo(8f); verticalLineTo(2f); horizontalLineTo(6f); verticalLineTo(4f); horizontalLineTo(5f)
                curveTo(3.89f, 4f, 3.01f, 4.9f, 3.01f, 6f); lineTo(3f, 20f)
                curveTo(3f, 21.1f, 3.89f, 22f, 5f, 22f); horizontalLineTo(19f)
                curveTo(20.1f, 22f, 21f, 21.1f, 21f, 20f); verticalLineTo(6f)
                curveTo(21f, 4.9f, 20.1f, 4f, 19f, 4f); close()
                moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(10f); horizontalLineTo(19f); close()
                moveTo(7f, 12f); horizontalLineTo(9f); verticalLineTo(14f); horizontalLineTo(7f); close()
                moveTo(11f, 12f); horizontalLineTo(13f); verticalLineTo(14f); horizontalLineTo(11f); close()
                moveTo(15f, 12f); horizontalLineTo(17f); verticalLineTo(14f); horizontalLineTo(15f); close()
            }
        }
    }

    val CalendarToday: ImageVector by lazy {
        vec("FgIcons.CalendarToday") {
            path(fill = fill) {
                moveTo(20f, 3f); horizontalLineTo(19f); verticalLineTo(1f); horizontalLineTo(17f); verticalLineTo(3f)
                horizontalLineTo(7f); verticalLineTo(1f); horizontalLineTo(5f); verticalLineTo(3f); horizontalLineTo(4f)
                curveTo(2.9f, 3f, 2f, 3.9f, 2f, 5f); verticalLineTo(21f)
                curveTo(2f, 22.1f, 2.9f, 23f, 4f, 23f); horizontalLineTo(20f)
                curveTo(21.1f, 23f, 22f, 22.1f, 22f, 21f); verticalLineTo(5f)
                curveTo(22f, 3.9f, 21.1f, 3f, 20f, 3f); close()
                moveTo(20f, 21f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineTo(20f); close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        vec("FgIcons.ChevronRight") {
            path(fill = fill) {
                moveTo(9.3f, 6.7f); lineTo(13.88f, 11.29f)
                curveTo(14.27f, 11.68f, 14.27f, 12.31f, 13.88f, 12.7f)
                lineTo(9.3f, 17.3f)
                curveTo(8.91f, 17.69f, 8.28f, 17.69f, 7.89f, 17.3f)
                curveTo(7.5f, 16.91f, 7.5f, 16.28f, 7.89f, 15.89f)
                lineTo(11.77f, 12f); lineTo(7.89f, 8.11f)
                curveTo(7.5f, 7.72f, 7.5f, 7.09f, 7.89f, 6.7f)
                curveTo(8.28f, 6.32f, 8.92f, 6.32f, 9.3f, 6.7f); close()
            }
        }
    }

    val Code: ImageVector by lazy {
        vec("FgIcons.Code") {
            path(fill = fill) {
                moveTo(9.4f, 16.6f); lineTo(4.8f, 12f); lineTo(9.4f, 7.4f); lineTo(8f, 6f)
                lineTo(2f, 12f); lineTo(8f, 18f); close()
                moveTo(14.6f, 16.6f); lineTo(19.2f, 12f); lineTo(14.6f, 7.4f); lineTo(16f, 6f)
                lineTo(22f, 12f); lineTo(16f, 18f); close()
            }
        }
    }

    val DeleteOutline: ImageVector by lazy {
        vec("FgIcons.DeleteOutline") {
            path(fill = fill) {
                moveTo(6f, 19f); curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f); horizontalLineTo(16f)
                curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f); verticalLineTo(7f); horizontalLineTo(6f); close()
                moveTo(8f, 9f); horizontalLineTo(16f); verticalLineTo(19f); horizontalLineTo(8f); close()
                moveTo(15.5f, 4f); lineTo(14.5f, 3f); horizontalLineTo(9.5f); lineTo(8.5f, 4f)
                horizontalLineTo(5f); verticalLineTo(6f); horizontalLineTo(19f); verticalLineTo(4f); close()
            }
        }
    }

    val DeleteSweep: ImageVector by lazy {
        vec("FgIcons.DeleteSweep") {
            path(fill = fill) {
                moveTo(15f, 16f); horizontalLineTo(19f); verticalLineTo(18f); horizontalLineTo(15f); close()
                moveTo(15f, 8f); horizontalLineTo(22f); verticalLineTo(10f); horizontalLineTo(15f); close()
                moveTo(15f, 12f); horizontalLineTo(21f); verticalLineTo(14f); horizontalLineTo(15f); close()
                moveTo(3f, 18f); curveTo(3f, 19.1f, 3.9f, 20f, 5f, 20f); horizontalLineTo(11f)
                curveTo(12.1f, 20f, 13f, 19.1f, 13f, 18f); verticalLineTo(8f); horizontalLineTo(3f); close()
                moveTo(14f, 5f); horizontalLineTo(11f); lineTo(10f, 4f); horizontalLineTo(6f)
                lineTo(5f, 5f); horizontalLineTo(2f); verticalLineTo(7f); horizontalLineTo(14f); close()
            }
        }
    }

    val ErrorOutline: ImageVector by lazy {
        vec("FgIcons.ErrorOutline") {
            path(fill = fill) {
                moveTo(11f, 15f); horizontalLineTo(13f); verticalLineTo(17f); horizontalLineTo(11f); close()
                moveTo(11f, 7f); horizontalLineTo(13f); verticalLineTo(13f); horizontalLineTo(11f); close()
                moveTo(11.99f, 2f); curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.47f, 22f, 11.99f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
                moveTo(12f, 20f); curveTo(7.58f, 20f, 4f, 16.42f, 4f, 12f)
                reflectiveCurveTo(7.58f, 4f, 12f, 4f); reflectiveCurveTo(20f, 7.58f, 20f, 12f)
                reflectiveCurveTo(16.42f, 20f, 12f, 20f); close()
            }
        }
    }

    val ExpandLess: ImageVector by lazy {
        vec("FgIcons.ExpandLess") {
            path(fill = fill) {
                moveTo(12f, 8f); lineTo(6f, 14f); lineTo(7.41f, 15.41f); lineTo(12f, 10.83f)
                lineTo(16.59f, 15.41f); lineTo(18f, 14f); close()
            }
        }
    }

    val ExpandMore: ImageVector by lazy {
        vec("FgIcons.ExpandMore") {
            path(fill = fill) {
                moveTo(16.59f, 8.59f); lineTo(12f, 13.17f); lineTo(7.41f, 8.59f); lineTo(6f, 10f)
                lineTo(12f, 16f); lineTo(18f, 10f); close()
            }
        }
    }

    val Login: ImageVector by lazy {
        vec("FgIcons.Login") {
            path(fill = fill) {
                moveTo(11f, 7f); lineTo(9.6f, 8.4f); lineTo(12.2f, 11f); horizontalLineTo(2f)
                verticalLineTo(13f); horizontalLineTo(12.2f); lineTo(9.6f, 15.6f); lineTo(11f, 17f)
                lineTo(16f, 12f); close()
                moveTo(20f, 19f); horizontalLineTo(12f); verticalLineTo(21f); horizontalLineTo(20f)
                curveTo(21.1f, 21f, 22f, 20.1f, 22f, 19f); verticalLineTo(5f)
                curveTo(22f, 3.9f, 21.1f, 3f, 20f, 3f); horizontalLineTo(12f); verticalLineTo(5f)
                horizontalLineTo(20f); close()
            }
        }
    }

    val Logout: ImageVector by lazy {
        vec("FgIcons.Logout", autoMirror = true) {
            path(fill = fill) {
                moveTo(17f, 7f); lineTo(15.59f, 8.41f); lineTo(18.17f, 11f); horizontalLineTo(8f)
                verticalLineTo(13f); horizontalLineTo(18.17f); lineTo(15.59f, 15.58f); lineTo(17f, 17f)
                lineTo(22f, 12f); close()
                moveTo(4f, 5f); horizontalLineTo(12f); verticalLineTo(3f); horizontalLineTo(4f)
                curveTo(2.9f, 3f, 2f, 3.9f, 2f, 5f); verticalLineTo(19f)
                curveTo(2f, 20.1f, 2.9f, 21f, 4f, 21f); horizontalLineTo(12f); verticalLineTo(19f)
                horizontalLineTo(4f); close()
            }
        }
    }

    val Mic: ImageVector by lazy {
        vec("FgIcons.Mic") {
            path(fill = fill) {
                moveTo(12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                verticalLineTo(5f)
                curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
                reflectiveCurveTo(9f, 3.34f, 9f, 5f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f); close()
                moveTo(17f, 11f)
                curveTo(17f, 13.76f, 14.76f, 16f, 12f, 16f)
                reflectiveCurveTo(7f, 13.76f, 7f, 11f)
                horizontalLineTo(5f)
                curveTo(5f, 14.53f, 7.61f, 17.43f, 11f, 17.92f)
                verticalLineTo(21f)
                horizontalLineTo(13f)
                verticalLineTo(17.92f)
                curveTo(16.39f, 17.43f, 19f, 14.53f, 19f, 11f)
                horizontalLineTo(17f); close()
            }
        }
    }

    val Newspaper: ImageVector by lazy {
        vec("FgIcons.Newspaper") {
            path(fill = fill) {
                moveTo(22f, 3f); lineTo(20.33f, 4.67f); lineTo(18.67f, 3f); lineTo(17f, 4.67f)
                lineTo(15.33f, 3f); lineTo(13.67f, 4.67f); lineTo(12f, 3f); lineTo(10.33f, 4.67f)
                lineTo(8.67f, 3f); lineTo(7f, 4.67f); lineTo(5.33f, 3f); lineTo(3.67f, 4.67f)
                lineTo(2f, 3f); verticalLineTo(19f); curveTo(2f, 20.1f, 2.9f, 21f, 4f, 21f)
                horizontalLineTo(20f); curveTo(21.1f, 21f, 22f, 20.1f, 22f, 19f); close()
                moveTo(11f, 19f); horizontalLineTo(4f); verticalLineTo(13f); horizontalLineTo(11f); close()
                moveTo(20f, 19f); horizontalLineTo(13f); verticalLineTo(17f); horizontalLineTo(20f); close()
                moveTo(20f, 15f); horizontalLineTo(13f); verticalLineTo(13f); horizontalLineTo(20f); close()
                moveTo(20f, 11f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineTo(20f); close()
            }
        }
    }

    val OpenInNew: ImageVector by lazy {
        vec("FgIcons.OpenInNew", autoMirror = true) {
            path(fill = fill) {
                moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineTo(12f); verticalLineTo(3f)
                horizontalLineTo(5f); curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f); verticalLineTo(19f)
                curveTo(3f, 20.1f, 3.89f, 21f, 5f, 21f); horizontalLineTo(19f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f); verticalLineTo(12f); horizontalLineTo(19f); close()
                moveTo(14f, 3f); verticalLineTo(5f); horizontalLineTo(17.59f); lineTo(7.76f, 14.83f)
                lineTo(9.17f, 16.24f); lineTo(19f, 6.41f); verticalLineTo(10f); horizontalLineTo(21f); verticalLineTo(3f); close()
            }
        }
    }

    val PersonAdd: ImageVector by lazy {
        vec("FgIcons.PersonAdd") {
            path(fill = fill) {
                moveTo(15f, 12f); curveTo(17.21f, 12f, 19f, 10.21f, 19f, 8f)
                reflectiveCurveTo(17.21f, 4f, 15f, 4f); reflectiveCurveTo(11f, 5.79f, 11f, 8f)
                reflectiveCurveTo(12.79f, 12f, 15f, 12f); close()
                moveTo(6f, 10f); verticalLineTo(7f); horizontalLineTo(4f); verticalLineTo(10f)
                horizontalLineTo(1f); verticalLineTo(12f); horizontalLineTo(4f); verticalLineTo(15f)
                horizontalLineTo(6f); verticalLineTo(12f); horizontalLineTo(9f); verticalLineTo(10f); close()
                moveTo(15f, 14f); curveTo(12.33f, 14f, 7f, 15.34f, 7f, 18f); verticalLineTo(20f)
                horizontalLineTo(23f); verticalLineTo(18f); curveTo(23f, 15.34f, 17.67f, 14f, 15f, 14f); close()
            }
        }
    }

    val PersonSearch: ImageVector by lazy {
        vec("FgIcons.PersonSearch") {
            path(fill = fill) {
                moveTo(10f, 12f); curveTo(12.21f, 12f, 14f, 10.21f, 14f, 8f)
                reflectiveCurveTo(12.21f, 4f, 10f, 4f); reflectiveCurveTo(6f, 5.79f, 6f, 8f)
                reflectiveCurveTo(7.79f, 12f, 10f, 12f); close()
                moveTo(10.35f, 14.01f); curveTo(7.62f, 13.91f, 2f, 15.27f, 2f, 18f)
                verticalLineTo(20f); horizontalLineTo(11.54f)
                curveTo(10.57f, 18.88f, 10f, 17.42f, 10f, 15.82f)
                curveTo(10f, 15.19f, 10.12f, 14.58f, 10.35f, 14.01f); close()
                moveTo(19.43f, 18.02f); curveTo(19.79f, 17.43f, 20f, 16.74f, 20f, 16f)
                curveTo(20f, 13.79f, 18.21f, 12f, 16f, 12f); reflectiveCurveTo(12f, 13.79f, 12f, 16f)
                reflectiveCurveTo(13.79f, 20f, 16f, 20f); curveTo(16.74f, 20f, 17.43f, 19.79f, 18.02f, 19.43f)
                lineTo(20.73f, 22.14f); lineTo(22.14f, 20.73f); close()
                moveTo(16f, 18f); curveTo(14.9f, 18f, 14f, 17.1f, 14f, 16f)
                reflectiveCurveTo(14.9f, 14f, 16f, 14f); reflectiveCurveTo(18f, 14.9f, 18f, 16f)
                reflectiveCurveTo(17.1f, 18f, 16f, 18f); close()
            }
        }
    }

    val Public: ImageVector by lazy {
        vec("FgIcons.Public") {
            path(fill = fill) {
                moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.48f, 22f, 12f, 22f); reflectiveCurveTo(22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
                moveTo(11f, 19.93f); curveTo(7.05f, 19.44f, 4f, 16.08f, 4f, 12f)
                curveTo(4f, 11.38f, 4.08f, 10.79f, 4.21f, 10.21f); lineTo(9f, 15f)
                verticalLineTo(16f); curveTo(9f, 17.1f, 9.9f, 18f, 11f, 18f); close()
                moveTo(17.9f, 17.39f); curveTo(17.64f, 16.58f, 16.9f, 16f, 16f, 16f)
                horizontalLineTo(15f); verticalLineTo(13f); curveTo(15f, 12.45f, 14.55f, 12f, 14f, 12f)
                horizontalLineTo(8f); verticalLineTo(10f); horizontalLineTo(10f)
                curveTo(10.55f, 10f, 11f, 9.55f, 11f, 9f); verticalLineTo(7f); horizontalLineTo(13f)
                curveTo(14.1f, 7f, 15f, 6.1f, 15f, 5f); verticalLineTo(4.59f)
                curveTo(17.93f, 5.78f, 20f, 8.65f, 20f, 12f)
                curveTo(20f, 14.08f, 19.2f, 15.97f, 17.9f, 17.39f); close()
            }
        }
    }

    val Save: ImageVector by lazy {
        vec("FgIcons.Save") {
            path(fill = fill) {
                moveTo(17f, 3f); horizontalLineTo(5f); curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f)
                verticalLineTo(19f); curveTo(3f, 20.1f, 3.89f, 21f, 5f, 21f); horizontalLineTo(19f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f); verticalLineTo(7f); close()
                moveTo(12f, 19f); curveTo(10.34f, 19f, 9f, 17.66f, 9f, 16f)
                reflectiveCurveTo(10.34f, 13f, 12f, 13f); reflectiveCurveTo(15f, 14.34f, 15f, 16f)
                reflectiveCurveTo(13.66f, 19f, 12f, 19f); close()
                moveTo(15f, 9f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineTo(15f); close()
            }
        }
    }

    val School: ImageVector by lazy {
        vec("FgIcons.School") {
            path(fill = fill) {
                moveTo(5f, 13.18f); verticalLineTo(17.18f); lineTo(12f, 21f); lineTo(19f, 17.18f)
                verticalLineTo(13.18f); lineTo(12f, 17f); close()
                moveTo(12f, 3f); lineTo(1f, 9f); lineTo(12f, 15f); lineTo(21f, 10.09f)
                verticalLineTo(17f); horizontalLineTo(23f); verticalLineTo(9f); close()
            }
        }
    }

    val Shield: ImageVector by lazy {
        vec("FgIcons.Shield") {
            path(fill = fill) {
                moveTo(12f, 2f); lineTo(4f, 5f); verticalLineTo(11.09f)
                curveTo(4f, 16.14f, 7.41f, 20.85f, 12f, 22f)
                curveTo(16.59f, 20.85f, 20f, 16.14f, 20f, 11.09f); verticalLineTo(5f); close()
            }
        }
    }

    val SportsSoccer: ImageVector by lazy {
        vec("FgIcons.SportsSoccer") {
            path(fill = fill) {
                moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.48f, 22f, 12f, 22f); reflectiveCurveTo(22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
                moveTo(13f, 5.3f); lineTo(14.35f, 4.35f); curveTo(16.17f, 4.91f, 17.71f, 6.14f, 18.68f, 7.75f)
                lineTo(18f, 9.25f); lineTo(16f, 9.8f); lineTo(13f, 7.65f); close()
                moveTo(11f, 5.3f); verticalLineTo(7.65f); lineTo(8f, 9.8f); lineTo(6f, 9.25f)
                lineTo(5.32f, 7.75f); curveTo(6.29f, 6.14f, 7.83f, 4.91f, 9.65f, 4.35f); close()
                moveTo(7.5f, 15.8f); lineTo(5.5f, 16.5f); curveTo(4.56f, 15.23f, 4f, 13.68f, 4f, 12f)
                lineTo(5.5f, 11.3f); lineTo(7.5f, 12f); lineTo(8.5f, 14.5f); close()
                moveTo(12f, 19.8f); curveTo(10.56f, 19.8f, 9.22f, 19.41f, 8.06f, 18.73f)
                lineTo(8.8f, 17f); horizontalLineTo(15.2f); lineTo(15.94f, 18.73f)
                curveTo(14.78f, 19.41f, 13.44f, 19.8f, 12f, 19.8f); close()
                moveTo(12f, 15f); lineTo(9.5f, 13.15f); lineTo(10.45f, 10.2f)
                horizontalLineTo(13.55f); lineTo(14.5f, 13.15f); close()
                moveTo(18.5f, 16.5f); lineTo(16.5f, 15.8f); lineTo(15.5f, 14.5f)
                lineTo(16.5f, 12f); lineTo(18.5f, 11.3f); lineTo(20f, 12f)
                curveTo(20f, 13.68f, 19.44f, 15.23f, 18.5f, 16.5f); close()
            }
        }
    }

    val StarOutline: ImageVector by lazy {
        vec("FgIcons.StarOutline") {
            path(fill = fill) {
                moveTo(22f, 9.24f); lineTo(14.81f, 8.62f); lineTo(12f, 2f); lineTo(9.19f, 8.63f)
                lineTo(2f, 9.24f); lineTo(7.46f, 13.97f); lineTo(5.82f, 21f); lineTo(12f, 17.27f)
                lineTo(18.18f, 21f); lineTo(16.55f, 13.97f); close()
                moveTo(12f, 15.4f); lineTo(8.24f, 17.67f); lineTo(9.24f, 13.39f); lineTo(5.92f, 10.51f)
                lineTo(10.3f, 10.13f); lineTo(12f, 6.1f); lineTo(13.71f, 10.14f)
                lineTo(18.09f, 10.52f); lineTo(14.77f, 13.4f); lineTo(15.77f, 17.68f); close()
            }
        }
    }

    val SwapHoriz: ImageVector by lazy {
        vec("FgIcons.SwapHoriz") {
            path(fill = fill) {
                moveTo(6.99f, 11f); lineTo(3f, 15f); lineTo(6.99f, 19f); verticalLineTo(16f)
                horizontalLineTo(14f); verticalLineTo(14f); horizontalLineTo(6.99f); close()
                moveTo(21f, 9f); lineTo(17.01f, 5f); verticalLineTo(8f); horizontalLineTo(10f)
                verticalLineTo(10f); horizontalLineTo(17.01f); verticalLineTo(13f); close()
            }
        }
    }

    val TableChart: ImageVector by lazy {
        vec("FgIcons.TableChart") {
            path(fill = fill) {
                moveTo(10f, 10.02f); horizontalLineTo(15f); verticalLineTo(21f); horizontalLineTo(10f); close()
                moveTo(17f, 21f); horizontalLineTo(20f); curveTo(21.1f, 21f, 22f, 20.1f, 22f, 19f)
                verticalLineTo(10f); horizontalLineTo(17f); close()
                moveTo(20f, 3f); horizontalLineTo(5f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
                verticalLineTo(8f); horizontalLineTo(22f); verticalLineTo(5f); curveTo(22f, 3.9f, 21.1f, 3f, 20f, 3f); close()
                moveTo(3f, 19f); curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f); horizontalLineTo(8f)
                verticalLineTo(10f); horizontalLineTo(3f); close()
            }
        }
    }

    val VerifiedUser: ImageVector by lazy {
        vec("FgIcons.VerifiedUser") {
            path(fill = fill) {
                moveTo(12f, 1f); lineTo(3f, 5f); verticalLineTo(11f)
                curveTo(3f, 16.55f, 6.84f, 21.74f, 12f, 23f)
                curveTo(17.16f, 21.74f, 21f, 16.55f, 21f, 11f); verticalLineTo(5f); close()
                moveTo(10f, 17f); lineTo(6f, 13f); lineTo(7.41f, 11.59f); lineTo(10f, 14.17f)
                lineTo(16.59f, 7.58f); lineTo(18f, 9f); close()
            }
        }
    }

    val Visibility: ImageVector by lazy {
        vec("FgIcons.Visibility") {
            path(fill = fill) {
                moveTo(12f, 4.5f); curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f)
                curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
                reflectiveCurveTo(21.27f, 16.39f, 23f, 12f)
                curveTo(21.27f, 7.61f, 17f, 4.5f, 12f, 4.5f); close()
                moveTo(12f, 17f); curveTo(9.24f, 17f, 7f, 14.76f, 7f, 12f)
                reflectiveCurveTo(9.24f, 7f, 12f, 7f); reflectiveCurveTo(17f, 9.24f, 17f, 12f)
                reflectiveCurveTo(14.76f, 17f, 12f, 17f); close()
                moveTo(12f, 9f); curveTo(10.34f, 9f, 9f, 10.34f, 9f, 12f)
                reflectiveCurveTo(10.34f, 15f, 12f, 15f); reflectiveCurveTo(15f, 13.66f, 15f, 12f)
                reflectiveCurveTo(13.66f, 9f, 12f, 9f); close()
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        vec("FgIcons.VisibilityOff") {
            path(fill = fill) {
                moveTo(12f, 7f); curveTo(14.76f, 7f, 17f, 9.24f, 17f, 12f)
                curveTo(17f, 12.65f, 16.87f, 13.26f, 16.64f, 13.83f); lineTo(19.56f, 16.75f)
                curveTo(21.07f, 15.49f, 22.26f, 13.86f, 23f, 12f)
                curveTo(21.27f, 7.61f, 17f, 4.5f, 12f, 4.5f)
                curveTo(10.6f, 4.5f, 9.26f, 4.75f, 8.02f, 5.2f); lineTo(10.17f, 7.35f)
                curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f); close()
                moveTo(2f, 4.27f); lineTo(4.28f, 6.55f); lineTo(4.74f, 7.01f)
                curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1f, 12f)
                curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
                curveTo(13.55f, 19.5f, 15.03f, 19.2f, 16.38f, 18.66f); lineTo(16.8f, 19.08f)
                lineTo(19.73f, 22f); lineTo(21f, 20.73f); lineTo(3.27f, 3f); close()
                moveTo(7.53f, 9.8f); lineTo(9.08f, 11.35f)
                curveTo(9.03f, 11.56f, 9f, 11.78f, 9f, 12f)
                curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
                curveTo(12.22f, 15f, 12.44f, 14.97f, 12.65f, 14.92f); lineTo(14.2f, 16.47f)
                curveTo(13.53f, 16.8f, 12.79f, 17f, 12f, 17f)
                curveTo(9.24f, 17f, 7f, 14.76f, 7f, 12f)
                curveTo(7f, 11.21f, 7.2f, 10.47f, 7.53f, 9.8f); close()
            }
        }
    }
}
