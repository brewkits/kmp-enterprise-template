package com.kmp.base.core.ui.component

import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions

/**
 * Comparison options shared by every snapshot test.
 *
 * Baselines are recorded on macOS but verified on Linux CI, and the two rasterise anti-aliased
 * edges slightly differently. Measured on CI: every differing pixel was off by at most 2/255 per
 * channel, a worst-case colour distance of 0.0136 (differ's distance is Euclidean over RGBA in
 * 0..1), above Roborazzi's default per-pixel tolerance of 0.007. 0.02 absorbs that noise while a
 * barely visible change (8/255 in one channel = 0.031) still fails. It is a per-pixel colour
 * tolerance, not a percentage of pixels allowed to change.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal val SnapshotOptions =
    RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(
            imageComparator = SimpleImageComparator(maxDistance = 0.02f)
        )
    )
