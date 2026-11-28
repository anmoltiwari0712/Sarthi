package `in`.sarthi.guide

import android.content.Context

internal data class FavoriteNavOption(
    val id: String,
    val labelRes: Int,
    val promptRes: Int,
)

internal val favoriteNavOptions = listOf(
    FavoriteNavOption("calls", R.string.fav_calls, R.string.fav_prompt_calls),
    FavoriteNavOption("messages", R.string.fav_messages, R.string.fav_prompt_messages),
    FavoriteNavOption("settings", R.string.fav_settings, R.string.fav_prompt_settings),
    FavoriteNavOption("clock", R.string.fav_clock, R.string.fav_prompt_clock),
    FavoriteNavOption("camera", R.string.fav_camera, R.string.fav_prompt_camera),
    FavoriteNavOption("youtube", R.string.fav_youtube, R.string.fav_prompt_youtube),
)

internal data class UserProfile(
    val name: String = "",
    val age: String = "",
    val speechPace: String = "normal",
    val favorites: Set<String> = emptySet(),
)

internal fun loadUserProfile(context: Context): UserProfile {
    val prefs = context.getSharedPreferences("guide", Context.MODE_PRIVATE)
    return UserProfile(
        name = prefs.getString("profile_name", "") ?: "",
        age = prefs.getString("profile_age", "") ?: "",
        speechPace = prefs.getString("speech_pace", "normal") ?: "normal",
        favorites = prefs.getStringSet("favorite_navs", emptySet())?.toSet() ?: emptySet(),
    )
}

internal fun saveUserProfile(context: Context, profile: UserProfile) {
    val prefs = context.getSharedPreferences("guide", Context.MODE_PRIVATE)
    prefs.edit()
        .putString("profile_name", profile.name.trim())
        .putString("profile_age", profile.age.filter(Char::isDigit).take(3))
        .putString("speech_pace", if (profile.speechPace == "slow") "slow" else "normal")
        .putStringSet("favorite_navs", profile.favorites.toSet())
        .apply()
}
