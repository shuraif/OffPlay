package com.ei.ownplayer.data.review

import android.app.Activity
import android.content.Context
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.domain.model.ReviewPolicy
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks Google Play to show its rating dialog after the 2nd and the 10th watched video ([ReviewPolicy]).
 *
 * Google decides whether the dialog really appears (it has a quota and never says whether it was shown), and it
 * only appears for builds installed from Google Play; elsewhere the request fails and nothing is shown. So a
 * milestone is marked handled only after Play accepted the request, and a failed request is not retried until the
 * app restarts. Nothing is asked before or after the dialog: no "do you like the app?" step.
 */
@Singleton
class ReviewPrompter @Inject constructor(
    @ApplicationContext context: Context,
    private val settings: SettingsRepository,
) {
    private val manager = ReviewManagerFactory.create(context)
    private var requestFailed = false

    /** Shows the dialog on [activity] if a milestone is due. Call only when the user is not watching a video. */
    suspend fun promptIfDue(activity: Activity) {
        if (requestFailed) return
        val current = settings.settings.first()
        if (!ReviewPolicy.isDue(current.completedPlaybacks, current.reviewPromptsHandled)) return
        try {
            val info = manager.requestReview()
            if (activity.isFinishing || activity.isDestroyed) return
            settings.setReviewPromptsHandled(ReviewPolicy.handledAfterPrompt(current.completedPlaybacks))
            manager.launchReview(activity, info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not installed from Play, Play Store missing or out of date, or no quota: skip quietly.
            requestFailed = true
        }
    }
}
