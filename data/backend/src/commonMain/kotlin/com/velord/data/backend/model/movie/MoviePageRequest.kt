package com.velord.data.backend.model.movie

import com.velord.model.movie.FilterType

data class MoviePageRequest(
    val page: Int,
    val rating: FilterType.Rating,
    val voteCount: FilterType.VoteCount,
)
