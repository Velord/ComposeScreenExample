package com.velord.data.backend.ktor.movie

import com.velord.data.backend.model.movie.MoviePageRequest
import com.velord.data.backend.model.movie.MovieRosterResponse

interface MovieNetworkDataSource {
    suspend fun getMovie(page: MoviePageRequest): MovieRosterResponse
}
