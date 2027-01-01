package com.velord.ui.feature.movie.model

import com.velord.core.resource.AppString
import com.velord.core.resource.AppStringResource
import com.velord.model.movie.FilterType
import com.velord.model.movie.MovieFilterOption

data class MovieFilterOptionUI(
    val type: FilterType,
    val name: AppStringResource
) {

    fun isValidRange(start: Float, end: Float): Boolean = when (type) {
        is FilterType.Rating -> start < end
        is FilterType.VoteCount -> start.toInt() < end.toInt()
    }

    fun getRangeStr(start: Float, end: Float): String = when (type) {
        is FilterType.Rating -> "$start..$end"
        is FilterType.VoteCount -> "${start.toInt()}..${end.toInt()}"
    }

    fun toDomain(start: Float, end: Float): MovieFilterOption {
        val updated = when (type) {
            is FilterType.Rating -> type.copy(start = start, end = end)
            is FilterType.VoteCount -> type.copy(start = start.toInt(), end = end.toInt())
        }

        return MovieFilterOption(updated)
    }

    companion object {
        fun fromDomain(option: MovieFilterOption): MovieFilterOptionUI = MovieFilterOptionUI(
            type = option.type,
            name = when (option.type) {
                is FilterType.Rating -> AppString.filter_by_rating
                is FilterType.VoteCount -> AppString.filter_by_vote_count
            }
        )
    }
}
