package com.ei.ownplayer.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

internal object SettingsKeys {
    val decoderMode = stringPreferencesKey("decoderMode")
    val backgroundPlay = stringPreferencesKey("backgroundPlay")
    val allowPassthrough = booleanPreferencesKey("allowPassthrough")
    val resumeBehavior = stringPreferencesKey("resumeBehavior")
    val afterVideoEnds = stringPreferencesKey("afterVideoEnds")
    val seekStepSec = intPreferencesKey("seekStepSec")
    val defaultSpeed = floatPreferencesKey("defaultSpeed")
    val rememberSpeed = booleanPreferencesKey("rememberSpeed")
    val rememberBrightness = booleanPreferencesKey("rememberBrightness")
    val lastBrightness = floatPreferencesKey("lastBrightness")
    val keepBoost = booleanPreferencesKey("keepBoost")
    val libraryViewMode = stringPreferencesKey("libraryViewMode")
    val folderViewMode = stringPreferencesKey("folderViewMode")
    val folderSort = stringPreferencesKey("folderSort")
    val videoSort = stringPreferencesKey("videoSort")
    val newBadgeDays = intPreferencesKey("newBadgeDays")
    val subtitleSize = floatPreferencesKey("subtitleSize")
    val subtitleColor = stringPreferencesKey("subtitleColor")
    val subtitleEdge = stringPreferencesKey("subtitleEdge")
    val subtitleBackground = floatPreferencesKey("subtitleBackground")
    val preferredAudioLang = stringPreferencesKey("preferredAudioLang")
    val preferredSubtitleLang = stringPreferencesKey("preferredSubtitleLang")
    val autoPip = booleanPreferencesKey("autoPip")
    val unlockMode = stringPreferencesKey("unlockMode")
    val seekWhileDragging = booleanPreferencesKey("seekWhileDragging")
    val longPressSpeed = booleanPreferencesKey("longPressSpeed")
    val aspectButton = stringPreferencesKey("aspectButton")
    val timeDisplay = stringPreferencesKey("timeDisplay")
    val gestureTutorialSeen = booleanPreferencesKey("gestureTutorialSeen")
    val selectionBarHintSeen = booleanPreferencesKey("selectionBarHintSeen")
    val themeChoice = stringPreferencesKey("themeChoice")
    val accentChoice = stringPreferencesKey("accentChoice")
    val completedPlaybacks = intPreferencesKey("completedPlaybacks")
    val reviewPromptsHandled = intPreferencesKey("reviewPromptsHandled")
}
