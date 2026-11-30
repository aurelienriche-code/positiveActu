package fr.positiveactu.app.ui.location

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.positiveactu.app.R
import fr.positiveactu.app.data.repository.UserLocation
import fr.positiveactu.app.domain.DetectedPlace
import fr.positiveactu.app.domain.LocationDetector
import java.text.Normalizer

/**
 * Choix de « ma ville » : position GPS ou ville de la liste, avec recherche
 * insensible aux accents (« besancon » trouve Besançon).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityPickerSheet(
    current: UserLocation,
    isLocating: Boolean,
    onUseMyLocation: () -> Unit,
    onCitySelected: (DetectedPlace) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val cities = remember(query) {
        val normalizedQuery = query.normalizedForSearch()
        LocationDetector.cities.filter { it.name.normalizedForSearch().contains(normalizedQuery) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxHeight(0.9f)) {
            Text(
                text = stringResource(R.string.city_picker_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Text(
                text = stringResource(R.string.city_picker_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.city_picker_use_my_location)) },
                supportingContent = {
                    Text(
                        if (current.isGpsBased) {
                            stringResource(R.string.city_picker_current, current.cityName)
                        } else {
                            stringResource(R.string.city_picker_approximate)
                        }
                    )
                },
                leadingContent = {
                    if (isLocating) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                },
                trailingContent = {
                    if (current.isGpsBased) Icon(Icons.Default.Check, contentDescription = stringResource(R.string.city_picker_selected))
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clickable(enabled = !isLocating, onClick = onUseMyLocation)
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.city_picker_search)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(cities, key = { it.name }) { city ->
                    val isSelected = !current.isGpsBased && current.cityName == city.name
                    ListItem(
                        headlineContent = { Text(city.name) },
                        trailingContent = {
                            if (isSelected) Icon(Icons.Default.Check, contentDescription = stringResource(R.string.city_picker_selected))
                        },
                        modifier = Modifier.clickable { onCitySelected(city) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                if (cities.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.city_picker_no_match),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun String.normalizedForSearch(): String =
    Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('-', ' ')
