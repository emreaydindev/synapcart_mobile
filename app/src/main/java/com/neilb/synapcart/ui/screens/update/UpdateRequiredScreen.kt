package com.neilb.synapcart.ui.screens.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.neilb.synapcart.R
import com.neilb.synapcart.ui.components.BrandHeader
import com.neilb.synapcart.ui.components.PrimaryButton
import com.neilb.synapcart.ui.theme.Dimens

/** Replaces the whole app when the server no longer supports this version. */
@Composable
fun UpdateRequiredScreen(storeUrl: String?) {
    val uriHandler = LocalUriHandler.current
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(Dimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXl, Alignment.CenterVertically)
    ) {
        BrandHeader(
            title = stringResource(R.string.update_required_title),
            subtitle = stringResource(R.string.update_required_body),
            markWidth = 64.dp
        )
        if (storeUrl != null) {
            PrimaryButton(text = stringResource(R.string.update_required_action), onClick = { uriHandler.openUri(storeUrl) })
        } else {
            Text(stringResource(R.string.update_required_no_store), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
