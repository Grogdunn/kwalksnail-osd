package dev.grogdunn.kwalksnailosd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.update_available
import dev.grogdunn.kwalksnailosd.generated.resources.update_dismiss
import dev.grogdunn.kwalksnailosd.generated.resources.update_open_release
import io.github.oshai.kotlinlogging.KotlinLogging
import org.jetbrains.compose.resources.stringResource
import java.awt.Desktop
import java.net.URI

private val updateLogger = KotlinLogging.logger {}

@Composable
internal fun UpdateBanner(
    update: AvailableUpdate,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colors.primary.copy(alpha = 0.10f),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.update_available, update.version),
                style = MaterialTheme.typography.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onOpenRelease,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(stringResource(Res.string.update_open_release), fontSize = 12.sp, maxLines = 1)
            }
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(stringResource(Res.string.update_dismiss), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

internal fun openReleasePage(url: String) {
    val target = if (isSafeReleaseUrl(url)) url else LATEST_RELEASE_PAGE
    try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(target))
            return
        }
        updateLogger.info { "Desktop browse is unavailable for $target" }
    } catch (exception: Exception) {
        updateLogger.info(exception) { "Could not open release page $target" }
    }
}
