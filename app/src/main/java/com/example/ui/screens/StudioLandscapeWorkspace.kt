package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.state.EditorState
import com.example.ui.MainStudioScreen

/**
 * StudioLandscapeWorkspace:
 * En el rediseño estilo Photoshop, ambos modos de Workspace utilizan el nuevo layout
 * unificado y adaptable. Se mantiene esta clase y WorkspaceMode por compatibilidad de firma.
 */
@Composable
fun StudioLandscapeWorkspace(editorState: EditorState) {
    MainStudioScreen(editorState = editorState)
}
