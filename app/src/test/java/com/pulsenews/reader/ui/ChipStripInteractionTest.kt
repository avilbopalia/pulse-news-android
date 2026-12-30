package com.pulsenews.reader.ui

import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.chip.Chip
import com.pulsenews.reader.R
import com.pulsenews.reader.data.NewsSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChipStripInteractionTest {
    @Test
    fun horizontalDragInsideChipStripIsNotInterceptedAsCategoryPageSwipe() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val layout = CategorySwipeLayout(context)
        var pageSwipe: Int? = null
        layout.onSwipe = { pageSwipe = it }
        val chipStripTop = 120f
        layout.canStartSwipe = { x, y ->
            CategorySwipeLayout.canStartPageSwipe(x, y, 400, 20, chipStripTop)
        }

        // Middle of the chip strip: parent must leave the gesture to HorizontalScrollView.
        assertFalse(layout.onInterceptTouchEvent(motion(MotionEvent.ACTION_DOWN, 200f, 160f)))
        assertFalse(layout.onInterceptTouchEvent(motion(MotionEvent.ACTION_MOVE, 40f, 160f)))
        layout.onTouchEvent(motion(MotionEvent.ACTION_UP, 40f, 160f))
        assertNull(pageSwipe)

        // Above the chips (top action-bar strip): a deliberate horizontal swipe changes one page.
        assertFalse(layout.onInterceptTouchEvent(motion(MotionEvent.ACTION_DOWN, 360f, 40f)))
        assertTrue(layout.onInterceptTouchEvent(motion(MotionEvent.ACTION_MOVE, 20f, 40f)))
        layout.onTouchEvent(motion(MotionEvent.ACTION_UP, 20f, 40f))
        assertEquals(1, pageSwipe)
    }

    @Test
    fun selectingVisibleChipDoesNotRecenterStripAndUnreadToggleUsesLatestState() {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val context = ContextThemeWrapper(base, R.style.Theme_Pulse)
        val scroll = HorizontalScrollView(context)
        val container = LinearLayout(context)
        container.orientation = LinearLayout.HORIZONTAL
        scroll.addView(container)
        var clickedCategory: String? = null
        var unreadArg: Boolean? = null
        val controller = FeedChipController(
            context = context,
            scroll = scroll,
            container = container,
            onCategory = { clickedCategory = it },
            onUnreadOnly = { unreadArg = it },
            onClearSourceFilter = {},
        )
        val categories = NewsSources.CATEGORY_ORDER

        fun layoutNow() {
            shadowOf(Looper.getMainLooper()).idle()
            scroll.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(320, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(120, android.view.View.MeasureSpec.EXACTLY),
            )
            scroll.layout(0, 0, 320, 120)
        }

        controller.update(UiState(category = "all", categories = categories, hasPriority = true))
        layoutNow()
        scroll.scrollTo(220, 0)
        layoutNow()

        val visibleTarget = (0 until container.childCount)
            .map { container.getChildAt(it) as Chip }
            .filter { (it.tag as? String)?.startsWith("cat:") == true }
            .first { chip -> chip.left >= 230 && chip.right <= 220 + scroll.width - 8 }
        val targetKey = (visibleTarget.tag as String).removePrefix("cat:")

        controller.update(UiState(category = targetKey, categories = categories, hasPriority = true))
        layoutNow()
        assertEquals("Visible chip selection must not recenter the chip strip", 220, scroll.scrollX)
        assertTrue(visibleTarget.isChecked)

        val childCount = container.childCount
        val unreadChip = (0 until container.childCount)
            .map { container.getChildAt(it) as Chip }
            .first { it.tag == "unreadOnly" }
        unreadChip.performClick()
        assertEquals(true, unreadArg)

        controller.update(
            UiState(
                category = targetKey,
                categories = categories,
                hasPriority = true,
                unreadOnly = true,
            )
        )
        scroll.scrollTo(240, 0)
        layoutNow()
        assertEquals("In-place chip updates must preserve horizontal scroll", 240, scroll.scrollX)
        assertEquals(childCount, container.childCount)
        assertTrue(unreadChip.isChecked)
        unreadChip.performClick()
        assertEquals(false, unreadArg)

        // Tapping a category chip still delivers its category callback normally.
        val categoryChip = (0 until container.childCount)
            .map { container.getChildAt(it) as Chip }
            .first { it.tag == "cat:india" }
        categoryChip.performClick()
        assertEquals("india", clickedCategory)
    }

    private fun motion(action: Int, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(1000L, 1010L, action, x, y, 0)
}
