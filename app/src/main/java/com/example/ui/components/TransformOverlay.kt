package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface

/**
 * 🎛️ Barra de control flotante HUD para la Transformación Libre.
 */
@Composable
fun BoxScope.TransformControlBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val session = editorState.transformSession
    val isFreeTransformVisible = editorState.selectedTool == Tool.FREE_TRANSFORM ||
            (session != null && !session.isMoveOnly)
    val isBottomBarVisible = editorState.selectedTool == Tool.FREE_TRANSFORM ||
            editorState.selectedTool == Tool.MOVE ||
            session != null

    AnimatedVisibility(
        visible = isFreeTransformVisible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
            .align(Alignment.TopCenter)
            .padding(top = 16.dp)
    ) {
        val session = editorState.transformSession

        Surface(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.8f), RoundedCornerShape(20.dp)),
            color = ElegantDarkSurface.copy(alpha = 0.95f)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Botón Cancelar (Descartar)
                IconButton(
                    onClick = { editorState.cancelTransform() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_cancel_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancelar Transformación",
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                }

                VerticalDivider(
                    color = ElegantDarkBorder.copy(alpha = 0.6f),
                    modifier = Modifier
                        .height(20.dp)
                        .padding(horizontal = 2.dp)
                )

                // 2. Voltear Horizontal
                IconButton(
                    onClick = { editorState.flipTransformHorizontal() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_flip_h_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Voltear Horizontal",
                        tint = if (session?.isFlippedH == true) ElegantDarkPrimary else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 3. Voltear Vertical
                IconButton(
                    onClick = { editorState.flipTransformVertical() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_flip_v_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Voltear Vertical",
                        tint = if (session?.isFlippedV == true) ElegantDarkPrimary else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 4. Rotar -90°
                IconButton(
                    onClick = { editorState.rotateTransformBy(-90f) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_rotate_ccw_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Rotate90DegreesCcw,
                        contentDescription = "Rotar -90°",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 5. Rotar +90°
                IconButton(
                    onClick = { editorState.rotateTransformBy(90f) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_rotate_cw_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Rotate90DegreesCw,
                        contentDescription = "Rotar +90°",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // 6. Proporcional Lock Toggle
                val isProportional = session?.isProportional ?: true
                IconButton(
                    onClick = { editorState.toggleTransformProportional() },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isProportional) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent)
                        .testTag("transform_proportional_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (isProportional) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (isProportional) "Escala Proporcional Activada" else "Escala Libre",
                        tint = if (isProportional) ElegantDarkPrimary else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 7. Restablecer (Reset)
                IconButton(
                    onClick = { editorState.resetTransform() },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("transform_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Restablecer Transformación",
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                VerticalDivider(
                    color = ElegantDarkBorder.copy(alpha = 0.6f),
                    modifier = Modifier
                        .height(20.dp)
                        .padding(horizontal = 2.dp)
                )

                // 8. Botón Confirmar (Aplicar)
                IconButton(
                    onClick = { editorState.commitTransform() },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = ElegantDarkPrimary,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .testTag("transform_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Confirmar y Aplicar Transformación",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    // 🎛️ Barra de Confirmación Inferior estilo Clip Studio Paint: [ ✕ Cancelar ] [ ✓ Aceptar ]
    AnimatedVisibility(
        visible = isBottomBarVisible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 24.dp)
    ) {
        Surface(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.9f), RoundedCornerShape(12.dp)),
            color = ElegantDarkSurface.copy(alpha = 0.96f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Cancelar
                Surface(
                    onClick = { editorState.cancelTransform() },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.testTag("transform_bottom_cancel_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Cancelar",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Aceptar
                Surface(
                    onClick = { editorState.commitTransform() },
                    shape = RoundedCornerShape(8.dp),
                    color = ElegantDarkPrimary,
                    modifier = Modifier.testTag("transform_bottom_confirm_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Aceptar",
                            color = Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
