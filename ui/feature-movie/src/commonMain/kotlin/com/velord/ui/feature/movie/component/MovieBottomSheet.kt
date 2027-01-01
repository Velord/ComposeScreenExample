package com.velord.ui.feature.movie.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velord.core.resource.AppString
import com.velord.core.resource.stringResource
import com.velord.core.ui.compose.preview.PreviewCombined
import com.velord.model.movie.MovieFilterOption
import com.velord.ui.feature.movie.model.MovieFilterOptionUI
import com.velord.ui.feature.movie.model.MovieSortOptionUI
import com.velord.ui.feature.movie.viewModel.MovieUiAction
import com.velord.ui.feature.movie.viewModel.MovieUiState

@Composable
internal fun MovieBottomSheet(
    uiState: MovieUiState,
    onAction: (MovieUiAction) -> Unit,
    isSortShowing: Boolean,
    isFilterShowing: Boolean,
    isInfoShowing: Boolean,
    onHideSort: () -> Unit,
    onHideFilter: () -> Unit,
    onHideInfo: () -> Unit,
) {
    Sheet(
        isShowing = isSortShowing,
        onHide = onHideSort,
    ) {
        uiState.sortOptionRoster.forEach { option ->
            SortOption(
                option = option,
                onClick = {
                    onHideSort()
                    onAction(MovieUiAction.SortOptionClick(option))
                },
            )
        }
    }
    Sheet(
        isShowing = isFilterShowing,
        onHide = onHideFilter,
    ) {
        uiState.movieFilterOptionRoster.forEach { option ->
            FilterOption(
                option = option,
                onOptionChange = { onAction(MovieUiAction.FilterOptionChange(it)) },
            )
        }
    }
    Sheet(
        isShowing = isInfoShowing,
        onHide = onHideInfo,
    ) {
        Info()
    }
}

@Composable
private fun SortOption(
    option: MovieSortOptionUI,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = option.isSelected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = option.isSelected,
            onClick = null,
            modifier = Modifier.minimumInteractiveComponentSize(),
        )
        Text(
            text = stringResource(option.name),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun FilterOption(
    option: MovieFilterOptionUI,
    onOptionChange: (MovieFilterOption) -> Unit,
) {
    val type = option.type
    val sliderState = key(type) {
        rememberRangeSliderState(
            startValue = type.start.toFloat(),
            endValue = type.end.toFloat(),
            steps = type.stepCount,
            trackRange = type.min.toFloat()..type.max.toFloat(),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 16.dp)
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium,
            )
    ) {
        Text(
            text = stringResource(option.name),
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        FilterSlider(
            option = option,
            sliderState = sliderState,
            onOptionChange = onOptionChange,
        )
        FilterRangeRow(
            option = option,
            sliderState = sliderState,
        )
    }
}

@Composable
private fun FilterSlider(
    option: MovieFilterOptionUI,
    sliderState: RangeSliderState,
    onOptionChange: (MovieFilterOption) -> Unit,
) {
    RangeSlider(
        state = sliderState,
        onValueChange = { range ->
            val start = range.start
            val end = range.endInclusive
            if (option.isValidRange(start, end)) {
                if (start != sliderState.startValue) sliderState.startValue = start
                if (end != sliderState.endValue) sliderState.endValue = end
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        onValueChangeFinished = {
            val updated = option.toDomain(sliderState.startValue, sliderState.endValue)
            if (updated.type != option.type) onOptionChange(updated)
        },
        colors = SliderDefaults.colors(
            inactiveTrackColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
}

@Composable
private fun FilterRangeRow(
    option: MovieFilterOptionUI,
    sliderState: RangeSliderState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = option.type.min.toString())
        val range = option.getRangeStr(sliderState.startValue, sliderState.endValue)
        Text(text = stringResource(AppString.range, range))
        Text(text = option.type.max.toString())
    }
}

@Composable
private fun Info() {
    InfoLink()
    Text(
        text = stringResource(AppString.info_description_movie),
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .verticalScroll(rememberScrollState()),
    )
}

@Composable
private fun InfoLink() {
    val url = stringResource(AppString.info_description_movie_url)
    val style = SpanStyle(color = Color.Gray, textDecoration = TextDecoration.Underline)
    val link = LinkAnnotation.Url(url, TextLinkStyles(style = style))
    Text(
        text = buildAnnotatedString {
            withLink(link) { append(url) }
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        modifier = Modifier.padding(16.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(
    isShowing: Boolean,
    onHide: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isShowing.not()) return

    ModalBottomSheet(
        onDismissRequest = onHide,
        content = content,
    )
}

@PreviewCombined
@Composable
private fun Preview() {
    MovieBottomSheet(
        uiState = MovieUiState.DEFAULT,
        onAction = {},
        isSortShowing = false,
        isFilterShowing = true,
        isInfoShowing = false,
        onHideSort = {},
        onHideFilter = {},
        onHideInfo = {},
    )
}
