package com.example.vista.data.remote.tmdb

import com.example.vista.data.local.dao.RecentSearchDao
import com.example.vista.data.local.entity.RecentSearchEntity
import com.example.vista.data.remote.shoofaflam.ShoofaflamRepository
import com.example.vista.domain.model.*
import com.example.vista.domain.repository.SearchRepository
import com.example.vista.util.sameTitle
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import java.io.IOException

@Singleton
class TmdbSearchRepository @Inject constructor(
    private val apiService: TmdbApiService,
    private val shoofaflamRepository: ShoofaflamRepository,
    private val recentSearchDao: RecentSearchDao
) : SearchRepository {
    private suspend fun <T> optionalRemote(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) { throw e }
    catch (_: Exception) { null }

    /**
     * Searches movies, series and people.
     *
     * Movies and TV are queried through their own typed endpoints (`/search/movie`, `/search/tv`),
     * never a blended endpoint, so a result can never be ambiguous about which namespace its id
     * belongs to — that ambiguity is what made series open unrelated films. `/search/person` is
     * used for people.
     *
     * Note: TMDB's search payloads carry no genre data, so [SearchFilters.genres] cannot be applied
     * here without a per-title details call; year, rating and sort filters are applied locally.
     */
    override suspend fun search(query: String, filters: SearchFilters): SearchResult = coroutineScope {
        val page = filters.page ?: 1
        
        // Use multi-search for "All" tab to reduce network overhead and improve speed.
        if (filters.type == SearchType.ALL) {
            try {
                val multiResults = async { optionalRemote { apiService.multiSearch(query, page) } }
                val localMovies = async { if (page == 1) optionalRemote { shoofaflamRepository.searchTitles(query, 5) }.orEmpty() else emptyList() }
                
                val response = multiResults.await() ?: throw IOException("Search is temporarily unavailable.")
                val results = response.results.orEmpty()
                val moviesList = mutableListOf<Movie>()
                val seriesList = mutableListOf<Series>()
                val peopleList = mutableListOf<Person>()
                
                results.forEach { res ->
                    when (res.mediaType) {
                        "movie" -> if (!res.title.isNullOrBlank()) moviesList.add(res.toDomainMovie())
                        "tv" -> if (!res.name.isNullOrBlank()) seriesList.add(res.toDomainSeries())
                        "person" -> if (!res.name.isNullOrBlank()) peopleList.add(res.toDomainPerson())
                    }
                }
                
                val localOnly = localMovies.await().filter { it.posterUrl?.isNotBlank() == true && it.title.isNotBlank() }.filterNot { local ->
                    moviesList.any { sameTitle(it.title, it.releaseYear, local.title, local.releaseYear) }
                }
                
                val filteredMovies = applyFilters(moviesList + localOnly, filters, { it.title }, { it.releaseYear }, { it.rating })
                val filteredSeries = applyFilters(seriesList, filters, { it.title }, { it.firstAirYear }, { it.rating })
                
                return@coroutineScope SearchResult(
                    movies = filteredMovies.distinctBy { it.id },
                    series = filteredSeries.distinctBy { it.id },
                    people = peopleList.distinctBy { it.id },
                    totalCount = (response.totalResults ?: results.size) + localOnly.size
                )
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                // Fallback to individual searches if multi-search fails
            }
        }

        val wantsMovies = filters.type == SearchType.MOVIES || filters.type == SearchType.ALL
        val wantsSeries = filters.type == SearchType.SERIES || filters.type == SearchType.ALL
        val wantsPeople = filters.type == SearchType.PEOPLE || filters.type == SearchType.ALL

        try {
            val movieResults = async {
                if (wantsMovies) optionalRemote { apiService.searchMovies(query, page) } else null
            }
            val tvResults = async {
                if (wantsSeries) optionalRemote { apiService.searchTvShows(query, page) } else null
            }
            val peopleResults = async {
                if (wantsPeople) optionalRemote { apiService.searchPeople(query, page) } else null
            }
            val localMovies = async {
                if (wantsMovies && page == 1) {
                    optionalRemote { shoofaflamRepository.searchTitles(query, 10) }.orEmpty()
                } else {
                    emptyList()
                }
            }

            val movieResponse = movieResults.await()
            val tvResponse = tvResults.await()
            val peopleResponse = peopleResults.await()
            val tmdbMovies = movieResponse?.results?.map { it.toDomainMovie() }
                ?.filter { it.title.isNotBlank() }
                .orEmpty()
            val tmdbSeries = tvResponse?.results?.map { it.toDomainSeries() }
                ?.filter { it.title.isNotBlank() }
                .orEmpty()
            val people = peopleResponse?.results?.map { it.toDomainPerson() }.orEmpty()
            if (movieResponse == null && tvResponse == null && peopleResponse == null && localMovies.await().isEmpty()) {
                throw IOException("Couldn't reach search. Check your connection and try again.")
            }

            // The local catalogue is a fallback: a title TMDB already found is dropped from it, and
            // the two are matched on title because they share no id space.
            val localOnly = localMovies.await()
                .filter { it.title.isNotBlank() }
                .filterNot { local ->
                    tmdbMovies.any { sameTitle(it.title, it.releaseYear, local.title, local.releaseYear) }
                }

            val movies = applyFilters(tmdbMovies + localOnly, filters, { it.title }, { it.releaseYear }, { it.rating })
            val series = applyFilters(tmdbSeries, filters, { it.title }, { it.firstAirYear }, { it.rating })

            SearchResult(
                movies = movies.distinctBy { it.id },
                series = series.distinctBy { it.id },
                people = people.distinctBy { it.id },
                totalCount = (movieResponse?.totalResults ?: 0) + (tvResponse?.totalResults ?: 0) +
                    (peopleResponse?.totalResults ?: 0) + localOnly.size
            )
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            throw IOException("Couldn't reach search. Check your connection and try again.", e)
        }
    }

    private fun <T> applyFilters(
        items: List<T>,
        filters: SearchFilters,
        title: (T) -> String,
        year: (T) -> Int?,
        rating: (T) -> Double?
    ): List<T> {
        val filtered = items.filter { item ->
            val itemYear = year(item)
            val itemRating = rating(item) ?: 0.0
            (filters.yearFrom == null || (itemYear != null && itemYear >= filters.yearFrom)) &&
                (filters.yearTo == null || (itemYear != null && itemYear <= filters.yearTo)) &&
                (filters.ratingFrom == null || itemRating >= filters.ratingFrom)
        }
        // TMDB already returns results in relevance order, so only re-sort when asked to.
        return when (filters.sortBy) {
            SortBy.POPULARITY -> filtered
            SortBy.RATING -> filtered.sortedByDescending { rating(it) ?: 0.0 }
            SortBy.YEAR -> filtered.sortedByDescending { year(it) ?: 0 }
            SortBy.TITLE -> filtered.sortedBy { title(it).lowercase() }
        }
    }

    // Recent searches live in Room: the ordered query returns them newest-first and the primary key
    // on `query` de-duplicates. The previous DataStore backing stored them as an unordered Set, so
    // "most recent first" was not guaranteed and single entries could not be removed.

    override fun getRecentSearches(): Flow<List<String>> =
        recentSearchDao.getRecentSearches().map { entities -> entities.map { it.query } }

    override suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        recentSearchDao.insert(RecentSearchEntity(query = trimmed, timestamp = System.currentTimeMillis()))
    }

    override suspend fun removeRecentSearch(query: String) {
        recentSearchDao.delete(query)
    }

    override suspend fun clearRecentSearches() {
        recentSearchDao.deleteAll()
    }

    override fun getTrendingSearches(): Flow<List<String>> {
        return flow {
            try {
                val trending = apiService.getTrendingMovies(1).results?.take(5)?.mapNotNull { it.title }
                    ?: emptyList()
                emit(trending)
            } catch (e: Exception) {
                // Fallback to static defaults when the network is unavailable.
                emit(listOf("Spider-Man", "Avengers", "Batman", "Inception", "Interstellar"))
            }
        }
    }
}
