package com.example.myvoronesh.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSString
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIRectFill
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.drawInRect
import platform.UIKit.popoverPresentationController

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberAchievementCardSharer(): (AchievementShareCardData) -> Boolean {
    return remember {
        { card ->
            val rootController = currentTopViewController()
            val image = renderAchievementCardUiImage(card)
            if (rootController == null || image == null) {
                false
            } else {
                val controller = UIActivityViewController(
                    activityItems = listOf(image, card.shareMessage),
                    applicationActivities = null
                )
                controller.popoverPresentationController?.let { popover ->
                    popover.sourceView = rootController.view
                    val bounds = rootController.view.bounds
                    val cx = bounds.useContents { size.width / 2.0 }
                    val cy = bounds.useContents { size.height / 2.0 }
                    popover.sourceRect = CGRectMake(cx, cy, 1.0, 1.0)
                }
                rootController.presentViewController(controller, animated = true, completion = null)
                true
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun renderAchievementCardUiImage(card: AchievementShareCardData): UIImage? {
    val width = 1080.0
    val height = 1350.0
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), true, 1.0)
    try {
        val bgColor = UIColor.colorWithRed(0.051, 0.055, 0.071, 1.0)
        bgColor.setFill()
        UIRectFill(CGRectMake(0.0, 0.0, width, height))

        val cardColor = UIColor.colorWithRed(0.082, 0.094, 0.129, 1.0)
        val yellowColor = UIColor.colorWithRed(1.0, 0.918, 0.361, 1.0)
        val darkInk = UIColor.colorWithRed(0.067, 0.075, 0.094, 1.0)
        val mutedColor = UIColor.colorWithRed(0.706, 0.729, 0.788, 1.0)
        val greenColor = UIColor.colorWithRed(0.659, 1.0, 0.651, 1.0)
        val boxColor = UIColor.colorWithRed(0.114, 0.133, 0.188, 1.0)

        val outerPath = UIBezierPath.bezierPathWithRoundedRect(
            CGRectMake(64.0, 76.0, width - 128.0, height - 152.0),
            cornerRadius = 56.0
        )
        cardColor.setFill()
        outerPath.fill()
        (if (card.unlocked) yellowColor else UIColor.colorWithRed(0.18, 0.20, 0.26, 1.0)).setStroke()
        outerPath.lineWidth = 3.0
        outerPath.stroke()

        val brandPill = UIBezierPath.bezierPathWithRoundedRect(
            CGRectMake(120.0, 140.0, 320.0, 72.0),
            cornerRadius = 36.0
        )
        yellowColor.setFill()
        brandPill.fill()
        drawText("MyVORONESH", CGRectMake(152.0, 156.0, 280.0, 44.0), UIFont.boldSystemFontOfSize(34.0), darkInk)

        val statusPill = UIBezierPath.bezierPathWithRoundedRect(
            CGRectMake(width - 430.0, 140.0, 310.0, 72.0),
            cornerRadius = 36.0
        )
        boxColor.setFill()
        statusPill.fill()
        drawText(
            card.unlockedBadgeLabel,
            CGRectMake(width - 410.0, 158.0, 270.0, 44.0),
            UIFont.boldSystemFontOfSize(28.0),
            if (card.unlocked) greenColor else mutedColor
        )

        val emblem = UIBezierPath.bezierPathWithOvalInRect(CGRectMake(120.0, 294.0, 192.0, 192.0))
        (if (card.unlocked) yellowColor else boxColor).setFill()
        emblem.fill()
        drawText(
            if (card.unlocked) "★" else "☆",
            CGRectMake(176.0, 336.0, 96.0, 100.0),
            UIFont.boldSystemFontOfSize(84.0),
            if (card.unlocked) darkInk else mutedColor
        )

        drawText(card.progressLabel, CGRectMake(354.0, 332.0, 560.0, 68.0), UIFont.boldSystemFontOfSize(54.0), yellowColor)
        drawText(card.explorerName, CGRectMake(354.0, 408.0, 560.0, 48.0), UIFont.systemFontOfSize(34.0), mutedColor)

        drawText(card.title, CGRectMake(120.0, 550.0, width - 240.0, 170.0), UIFont.boldSystemFontOfSize(66.0), UIColor.whiteColor)
        drawText(card.subtitle, CGRectMake(120.0, 740.0, width - 240.0, 190.0), UIFont.systemFontOfSize(38.0), mutedColor)

        val leftBox = UIBezierPath.bezierPathWithRoundedRect(
            CGRectMake(120.0, 990.0, width / 2.0 - 138.0, 180.0),
            cornerRadius = 32.0
        )
        boxColor.setFill()
        leftBox.fill()
        drawText(card.streakBadgeLabel, CGRectMake(152.0, 1030.0, 340.0, 56.0), UIFont.boldSystemFontOfSize(40.0), yellowColor)
        drawText("Voronezh Quest", CGRectMake(152.0, 1098.0, 340.0, 40.0), UIFont.systemFontOfSize(28.0), mutedColor)

        val rightBox = UIBezierPath.bezierPathWithRoundedRect(
            CGRectMake(width / 2.0 + 18.0, 990.0, width / 2.0 - 138.0, 180.0),
            cornerRadius = 32.0
        )
        boxColor.setFill()
        rightBox.fill()
        drawText(card.rewardBadgeLabel, CGRectMake(width / 2.0 + 50.0, 1030.0, 340.0, 56.0), UIFont.boldSystemFontOfSize(40.0), yellowColor)
        drawText("Achievement", CGRectMake(width / 2.0 + 50.0, 1098.0, 340.0, 40.0), UIFont.systemFontOfSize(28.0), mutedColor)

        drawText("myvoronez.deartdevops.tech", CGRectMake(300.0, 1210.0, 480.0, 40.0), UIFont.systemFontOfSize(26.0), mutedColor)

        return UIGraphicsGetImageFromCurrentImageContext()
    } finally {
        UIGraphicsEndImageContext()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun drawText(
    text: String,
    rect: kotlinx.cinterop.CValue<platform.CoreGraphics.CGRect>,
    font: UIFont,
    color: UIColor
) {
    @Suppress("CAST_NEVER_SUCCEEDS")
    val nsString = text as NSString
    val attrs = mapOf<Any?, Any?>(
        NSFontAttributeName to font,
        NSForegroundColorAttributeName to color
    )
    nsString.drawInRect(rect, withAttributes = attrs)
}

private fun currentTopViewController(): UIViewController? {
    val keyWindow = UIApplication.sharedApplication.keyWindow
        ?: UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow
    var top = keyWindow?.rootViewController
    while (top?.presentedViewController != null) {
        top = top?.presentedViewController
    }
    return top
}
