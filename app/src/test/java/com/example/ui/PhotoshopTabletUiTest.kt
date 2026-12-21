package com.example.ui

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.components.PsDockRight
import com.example.ui.components.PsToolbarRail
import com.example.model.DocumentSettings
import com.example.model.ProjectType
import com.example.model.WorkspaceMode
import com.example.ui.studio10.Studio10ToolDock
import com.example.ui.studio10.Studio10TopDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoshopTabletUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testSwitchingToolInToolbar() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val editorState = EditorState(context)

        // Initially tool is BRUSH
        assertEquals(Tool.BRUSH, editorState.selectedTool)

        composeTestRule.setContent {
            PsToolbarRail(editorState = editorState)
        }

        composeTestRule.waitForIdle()

        // Click Move tool
        composeTestRule.onNodeWithTag("ps_tool_MOVE").performClick()
        composeTestRule.waitForIdle()

        assertEquals(Tool.MOVE, editorState.selectedTool)
    }

    @Test
    fun testCollapsingAndOpeningDockPanel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val editorState = EditorState(context)

        assertFalse(editorState.isDockCollapsed)

        composeTestRule.setContent {
            PsDockRight(editorState = editorState)
        }

        composeTestRule.waitForIdle()

        // Click collapse button
        composeTestRule.onNodeWithTag("ps_dock_toggle_collapse").performClick()
        composeTestRule.waitForIdle()

        assertTrue(editorState.isDockCollapsed)

        // Click a tab icon to expand and open that panel
        composeTestRule.onNodeWithTag("ps_dock_tab_color").performClick()
        composeTestRule.waitForIdle()

        assertFalse(editorState.isDockCollapsed)
        assertEquals("color", editorState.activeDockTab)
    }

    @Test
    fun testStudio10ToolAndDesignSwitch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val editorState = EditorState(context)
        editorState.createNewDocument(DocumentSettings(1280, 720, 150), "Test Studio 1.0")
        editorState.switchWorkspaceMode(WorkspaceMode.STUDIO_1_0)

        composeTestRule.setContent {
            androidx.compose.foundation.layout.Column {
                Studio10TopDeck(editorState = editorState)
                Studio10ToolDock(editorState = editorState)
            }
        }

        composeTestRule.waitForIdle()

        // Select Eraser in Studio 1.0 tool rail
        composeTestRule.onNodeWithTag("studio10_tool_ERASER").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Tool.ERASER, editorState.selectedTool)

        // Switch document from Drawing mode to Animation mode
        composeTestRule.onNodeWithTag("studio10_mode_animation").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ProjectType.ANIMATION, editorState.document?.projectType)

        // Switch back to Classic Photoshop design without losing data
        composeTestRule.onNodeWithTag("studio10_switch_classic_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(WorkspaceMode.SIMPLE, editorState.workspaceMode)
    }

    @Test
    fun testBrushEdgeModeSelectorUpdatesActiveBrush() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val editorState = EditorState(context)

        composeTestRule.setContent {
            com.example.ui.components.PsContextualOptionsBar(editorState = editorState)
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("brush_edge_DURA").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.example.model.BrushEdgeMode.DURA, editorState.activeBrush.edgeMode)

        composeTestRule.onNodeWithTag("brush_edge_DIFU").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.example.model.BrushEdgeMode.DIFU, editorState.activeBrush.edgeMode)

        composeTestRule.onNodeWithTag("brush_edge_SUAVE").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.example.model.BrushEdgeMode.SUAVE, editorState.activeBrush.edgeMode)
    }
}
