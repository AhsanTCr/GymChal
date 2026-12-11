package com.example

import com.example.config.AppConfig
import com.example.database.AttendanceRecordDoc
import com.example.database.DailyFoodLogDoc
import com.example.database.LeaderboardStatDoc
import com.example.database.MembershipRecordDoc
import com.example.integration.StandardGymSyncBridge
import com.example.models.AdminOverviewPeriod
import com.example.models.DataSourceType
import com.example.models.LeaderboardCategory
import com.example.models.MemberActivitySegment
import com.example.models.MembershipStatus
import com.example.models.NutritionChartPeriod
import com.example.services.SampleGymData
import com.example.utils.AdminAnalyticsEngine
import com.example.utils.AvatarUtils
import com.example.utils.DateTimeUtils
import com.example.updater.AppUpdateManagerState
import com.example.updater.AppUpdateStage
import com.example.utils.GitHubReleaseChecker
import com.example.utils.GitHubReleaseResult
import com.example.utils.MembershipCycleCalculator
import com.example.utils.NutritionAnalyticsEngine
import com.example.utils.QrAntiFraudVerifier
import com.example.utils.QrMatrixGenerator
import com.example.utils.QrVerificationResult
import com.example.utils.StreakAndLeaderboardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class GymArchitectureTest {

    @Test
    fun `membership cycle anchors directly to payment date`() {
        val (start, end) = DateTimeUtils.calculateCycleFromPaymentDate(2026, 12, 4)
        assertEquals("Dec 4, 2026", start)
        assertEquals("Jan 4, 2027", end)
    }

    @Test
    fun `membership cycle calculator derives active expiring and overdue states`() {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val now = Calendar.getInstance()
        val futureEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 15) }
        val soonEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 2) }
        val oldEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }

        assertEquals(
            MembershipStatus.ACTIVE,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(futureEnd.time), now.timeInMillis)
        )
        assertEquals(
            MembershipStatus.EXPIRING_SOON,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(soonEnd.time), now.timeInMillis)
        )
        assertEquals(
            MembershipStatus.PAYMENT_OVERDUE,
            MembershipCycleCalculator.parseStatus("ACTIVE", fmt.format(oldEnd.time), now.timeInMillis)
        )
        val overview = MembershipCycleCalculator.toOverview(
            MembershipRecordDoc(status = "ACTIVE", cycleStartDate = fmt.format(now.time), cycleEndDate = fmt.format(futureEnd.time)),
            emptyList(),
            now.timeInMillis
        )
        assertEquals(MembershipStatus.ACTIVE, overview.status)
    }

    @Test
    fun `nutrition missing data rules estimate 1 and 2 missing days and mark 3 plus as not tracked`() {
        val keys = listOf(
            "2026-11-01", // logged 120g
            "2026-11-02", // 1 missing day -> ESTIMATED (140g avg of 120 & 160)
            "2026-11-03", // logged 160g
            "2026-11-04", // 2 consecutive missing -> ESTIMATED
            "2026-11-05", // 2 consecutive missing -> ESTIMATED
            "2026-11-06", // logged 140g
            "2026-11-07", // 3 consecutive missing -> MISSING (Not tracked)
            "2026-11-08", // 3 consecutive missing -> MISSING (Not tracked)
            "2026-11-09"  // 3 consecutive missing -> MISSING (Not tracked)
        )
        val logs = mapOf(
            "2026-11-01" to DailyFoodLogDoc(dateKey = "2026-11-01", totalProteinGrams = 120, foodsCount = 5),
            "2026-11-03" to DailyFoodLogDoc(dateKey = "2026-11-03", totalProteinGrams = 160, foodsCount = 7),
            "2026-11-06" to DailyFoodLogDoc(dateKey = "2026-11-06", totalProteinGrams = 140, foodsCount = 6)
        )

        val resolved = NutritionAnalyticsEngine.resolveDailySeriesWithMissingRules(keys, logs)
        assertEquals(DataSourceType.LOGGED, resolved[0].third)
        assertEquals(120, resolved[0].second)

        // Single missing day estimated using suitable average (140g)
        assertEquals(DataSourceType.ESTIMATED, resolved[1].third)
        assertEquals(140, resolved[1].second)

        // Two consecutive missing days estimated using suitable average
        assertEquals(DataSourceType.ESTIMATED, resolved[3].third)
        assertEquals(DataSourceType.ESTIMATED, resolved[4].third)

        // Three consecutive missing days NEVER estimated -> MISSING
        assertEquals(DataSourceType.MISSING, resolved[6].third)
        assertEquals(0, resolved[6].second)
        assertEquals(DataSourceType.MISSING, resolved[7].third)
        assertEquals(DataSourceType.MISSING, resolved[8].third)
    }

    @Test
    fun `nutrition totals support multiple servings per food`() {
        val (protein, calories, foodsCount) = NutritionAnalyticsEngine.calculateTotals(
            mapOf("f_eggs" to 2, "f_chicken" to 1)
        )
        assertEquals(2, foodsCount)
        assertEquals(18 * 2 + 42, protein)
        assertEquals(210 * 2 + 265, calories)
    }

    @Test
    fun `qr anti fraud verifier validates live rotating code and blocks stale screenshots and duplicates`() {
        val now = 1_763_320_000_000L
        val validPayload = QrAntiFraudVerifier.generateRotatingEntrancePayload(nowMillis = now)
        val ok = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = false,
            nowMillis = now
        )
        assertTrue(ok is QrVerificationResult.Valid)

        // Duplicate same-day scan fails
        val dup = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = true,
            nowMillis = now
        )
        assertTrue(dup is QrVerificationResult.Invalid)

        // Expired screenshot (10 minutes old) fails
        val stalePayload = QrAntiFraudVerifier.generateRotatingEntrancePayload(nowMillis = now - 600_000L)
        val stale = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = stalePayload,
            alreadyCheckedInToday = false,
            nowMillis = now
        )
        assertTrue(stale is QrVerificationResult.Invalid)

        // Out of range location fails
        val outOfRange = QrAntiFraudVerifier.verifyCheckIn(
            rawPayload = validPayload,
            alreadyCheckedInToday = false,
            nowMillis = now,
            memberLat = 37.85,
            memberLng = -122.42,
            gymLat = AppConfig.DEFAULT_GYM_LATITUDE,
            gymLng = AppConfig.DEFAULT_GYM_LONGITUDE,
            allowedRadiusMeters = 500.0
        )
        assertTrue(outOfRange is QrVerificationResult.Invalid)
    }

    @Test
    fun `streak engine computes consecutive streak longest streak and weekly consistency`() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 16, 10, 0, 0)
        }
        val records = listOf(
            AttendanceRecordDoc(dateKey = "2026-11-16"),
            AttendanceRecordDoc(dateKey = "2026-11-15"),
            AttendanceRecordDoc(dateKey = "2026-11-14"),
            AttendanceRecordDoc(dateKey = "2026-11-12"),
            AttendanceRecordDoc(dateKey = "2026-11-11"),
            AttendanceRecordDoc(dateKey = "2026-11-10")
        )
        val metrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(records, today)
        assertEquals(3, metrics.currentStreakDays)
        assertEquals(3, metrics.longestStreakDays)
        assertEquals(6, metrics.monthlyVisits)
        assertEquals(1, metrics.weeklyTargetMetWeeks)
    }

    @Test
    fun `sunday holiday adds automatic plus 1 streak day after saturday scan and bridges to monday`() {
        // 2026-11-14 is Saturday, 2026-11-15 is Sunday, 2026-11-16 is Monday
        val sunday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 15, 11, 0, 0) }
        val satOnly = listOf(AttendanceRecordDoc(dateKey = "2026-11-14"))
        val sundayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satOnly, sunday)
        assertEquals(2, sundayMetrics.currentStreakDays)
        assertEquals(1, sundayMetrics.totalWorkouts)

        val monday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 16, 11, 0, 0) }
        val satAndMon = listOf(
            AttendanceRecordDoc(dateKey = "2026-11-14"),
            AttendanceRecordDoc(dateKey = "2026-11-16")
        )
        val mondayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satAndMon, monday)
        assertEquals(3, mondayMetrics.currentStreakDays)
        assertEquals(3, mondayMetrics.longestStreakDays)
        assertEquals(2, mondayMetrics.totalWorkouts)

        // Missing Monday breaks the streak by Tuesday
        val tuesday = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 17, 11, 0, 0) }
        val tuesdayMetrics = StreakAndLeaderboardEngine.computeAttendanceMetrics(satOnly, tuesday)
        assertEquals(0, tuesdayMetrics.currentStreakDays)
    }

    @Test
    fun `leaderboard engine ranks members accurately across all four categories`() {
        val stats = listOf(
            LeaderboardStatDoc(userId = "u1", memberName = "Jordan", currentStreakDays = 10, healthyHabitsScore = 75, weeklyTargetMetWeeks = 4, verifiedReferralsCount = 1),
            LeaderboardStatDoc(userId = "u2", memberName = "Elena", currentStreakDays = 6, healthyHabitsScore = 96, weeklyTargetMetWeeks = 7, verifiedReferralsCount = 5)
        )
        val streakRank = StreakAndLeaderboardEngine.rankEntries(stats, LeaderboardCategory.ATTENDANCE_STREAK, "u1")
        assertEquals("u1", streakRank.first().memberId)
        assertTrue(streakRank.first().isCurrentUser)

        val referralRank = StreakAndLeaderboardEngine.rankEntries(stats, LeaderboardCategory.REFERRAL_CHAMPION, "u1")
        assertEquals("u2", referralRank.first().memberId)
    }

    @Test
    fun `all four leaderboard categories return ranked entries`() {
        LeaderboardCategory.entries.forEach { category ->
            val entries = SampleGymData.getLeaderboardEntries(category)
            assertTrue("Category $category should have podium + list", entries.size >= 6)
            assertEquals(1, entries.first().rank)
        }
    }

    @Test
    fun `avatar initials extraction handles full and single names`() {
        assertEquals("JV", AvatarUtils.extractInitials("Jordan Vance"))
        assertEquals("AP", AvatarUtils.extractInitials(""))
    }

    @Test
    fun `admin passcode SHA-256 verification accepts exact passcode and rejects wrong input`() {
        assertTrue(AdminAnalyticsEngine.verifyAdminPasscode("waliandsons326842"))
        assertFalse(AdminAnalyticsEngine.verifyAdminPasscode("wrongpasscode"))
        assertFalse(AdminAnalyticsEngine.verifyAdminPasscode(""))
    }

    @Test
    fun `qr matrix generator builds square ISO module grid for entrance code`() {
        val payload = QrAntiFraudVerifier.generateRotatingEntrancePayload()
        val matrix = QrMatrixGenerator.encode(payload)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix.first().size)
    }

    @Test
    fun `external gym sync bridge exports and deduplicates CSV and JSON bundles`() {
        val bridge = StandardGymSyncBridge()
        val csv = """
            memberCode,fullName
            GP-101,Jordan
            GP-101,Jordan
            GP-102,Elena
        """.trimIndent()
        val preview = bridge.previewInboundPayload(csv)
        assertEquals("CSV Roster", preview.formatDetected)
        assertEquals(3, preview.recordCount)
        assertEquals(2, preview.deduplicatedIdsCount)
    }

    @Test
    fun `github release checker parses latest GymChal APK asset digest and compares actual versions`() {
        val sampleDigest = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"
        val sampleJson = """
            {
              "tag_name": "+v1.2.0+0.67",
              "name": "GymChal v1.2.0",
              "published_at": "2026-11-16T10:30:00Z",
              "html_url": "https://github.com/AhsanTCr/GymChal/releases/tag/%2Bv1.2.0%2B0.67",
              "body": "- Added Admin Portal\n- Improved QR Speed",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "size": 12000000,
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/tag/app-debug.apk"
                },
                {
                  "name": "GymChal-v1.2.0-release.apk",
                  "size": 18500000,
                  "digest": "sha256:$sampleDigest",
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/tag/GymChal-v1.2.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseReleaseJson(sampleJson)!!
        assertEquals("1.2.0", parsed.version)
        assertEquals("2026-11-16", parsed.releaseDate)
        assertEquals("GymChal-v1.2.0-release.apk", parsed.apkAssetName)
        assertEquals(18500000L, parsed.apkSizeBytes)
        assertEquals(sampleDigest, parsed.sha256Digest)
        assertTrue(parsed.downloadUrl!!.endsWith("GymChal-v1.2.0-release.apk"))
        assertEquals(2, parsed.highlights.size)
        assertTrue(GitHubReleaseChecker.isNewerVersion(parsed.version, "1.0.0"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("1.0.0", parsed.version))
    }

    @Test
    fun `github release checker extracts actual versions when tags contain random plus 0_55 to 0_85 push noise`() {
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("+v1.0.12+0.67"))
        assertEquals("1.0.11", GitHubReleaseChecker.extractActualVersion("p+1.0.11+.74"))
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("a+0.68+1.0.12"))
        assertEquals("1.0.12", GitHubReleaseChecker.extractActualVersion("+0.68-1.0.12"))
        assertEquals("2.1", GitHubReleaseChecker.extractActualVersion("+v2.1+0.81"))

        assertTrue(GitHubReleaseChecker.isNewerVersion("+v1.0.12+0.67", "1.0.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("+v1.0.11+0.85", "1.0.11"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("+v1.0.10+0.79", "1.0.11"))
    }

    @Test
    fun `auto update dialog state shows for newer APK release and respects tag dismissal`() {
        val sampleDigest = "b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef011"
        val ciReleaseJson = """
            {
              "tag_name": "+v1.0.12+0.73",
              "name": "GymChal v1.0.12",
              "published_at": "2026-12-11T04:00:00Z",
              "body": "## GymChal v1.0.12\n- SHA-256: `$sampleDigest`",
              "assets": [
                {
                  "name": "GymChal-v1.0.12-release.apk",
                  "size": 19200000,
                  "browser_download_url": "https://github.com/AhsanTCr/GymChal/releases/download/%2Bv1.0.12%2B0.73/GymChal-v1.0.12-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GitHubReleaseChecker.parseReleaseJson(ciReleaseJson)!!
        assertEquals(sampleDigest, parsed.sha256Digest)

        val stateAvailable = AppUpdateManagerState(
            stage = AppUpdateStage.UPDATE_AVAILABLE,
            installedVersion = "1.0.11",
            release = parsed
        )
        assertTrue(stateAvailable.shouldShowAutoUpdateDialog)

        val stateDismissed = stateAvailable.copy(dialogDismissedForTag = parsed.tagName)
        assertFalse(stateDismissed.shouldShowAutoUpdateDialog)

        val stateUpToDate = AppUpdateManagerState(
            stage = AppUpdateStage.UP_TO_DATE,
            installedVersion = "1.0.12",
            release = parsed
        )
        assertFalse(stateUpToDate.shouldShowAutoUpdateDialog)
    }

    @Test
    fun `github web html and expanded assets fallback parses release without REST API`() {
        val sampleDigest = "c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef01234"
        val releaseHtml = """
            <html>
              <head><title>Release GymChal v1.0.12+0.73 · AhsanTCr/GymChal</title></head>
              <body>
                <h1 class="d-inline mr-3">GymChal v1.0.12+0.73</h1>
                <relative-time datetime="2026-12-11T05:20:00Z">now</relative-time>
                <div class="markdown-body my-3">
                  <div class="markdown-heading"><h2>GymChal v1.0.12+0.73 (Build #13)</h2></div>
                  <ul>
                    <li>Asset: <code>GymChal-v1.0.12+0.73-release.apk</code></li>
                    <li>SHA-256: <code>$sampleDigest</code></li>
                  </ul>
                </div>
                <include-fragment src="https://github.com/AhsanTCr/GymChal/releases/expanded_assets/v1.0.12%2B0.73"></include-fragment>
              </body>
            </html>
        """.trimIndent()
        val expandedAssetsHtml = """
            <ul>
              <li>
                <a href="/AhsanTCr/GymChal/releases/download/v1.0.12%2B0.73/GymChal-v1.0.12%2B0.73-release.apk">
                  <span>GymChal-v1.0.12+0.73-release.apk</span>
                </a>
                <span>19.5 MB</span>
              </li>
              <li>
                <a href="/AhsanTCr/GymChal/releases/download/v1.0.12%2B0.73/GymChal-v1.0.12%2B0.73-release.apk.sha256">
                  <span>GymChal-v1.0.12+0.73-release.apk.sha256</span>
                </a>
                <span>96 Bytes</span>
              </li>
            </ul>
        """.trimIndent()

        val parsed = GitHubReleaseChecker.parseGitHubReleaseWebHtml(
            repoSlug = "AhsanTCr/GymChal",
            releaseUrl = "https://github.com/AhsanTCr/GymChal/releases/tag/v1.0.12%2B0.73",
            releaseHtml = releaseHtml,
            expandedAssetsHtml = expandedAssetsHtml,
            encodedTagHint = "v1.0.12%2B0.73"
        )!!

        assertEquals("v1.0.12+0.73", parsed.tagName)
        assertEquals("1.0.12", parsed.version)
        assertEquals("GymChal v1.0.12+0.73", parsed.releaseName)
        assertEquals("2026-12-11", parsed.releaseDate)
        assertEquals("GymChal-v1.0.12+0.73-release.apk", parsed.apkAssetName)
        assertEquals(sampleDigest, parsed.sha256Digest)
        assertTrue(parsed.downloadUrl!!.endsWith(".apk"))
        assertTrue(parsed.apkSizeBytes > 19_000_000L)
        assertTrue(GitHubReleaseChecker.isNewerVersion(parsed.version, "1.0.11"))
    }

    @Test
    fun `github atom feed fallback extracts tag and notes without REST API`() {
        val atomXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/12345/v1.0.13%2B0.61</id>
                <updated>2026-12-11T05:30:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/AhsanTCr/GymChal/releases/tag/v1.0.13%2B0.61"/>
                <title>GymChal v1.0.13+0.61</title>
                <content type="html">&lt;p&gt;Build #14&lt;/p&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val meta = GitHubReleaseChecker.parseFirstAtomEntryMeta(atomXml)!!
        assertEquals("v1.0.13+0.61", meta.tagName)
        assertEquals("GymChal v1.0.13+0.61", meta.title)
        assertEquals("2026-12-11", meta.updatedDate)
        assertEquals("1.0.13", GitHubReleaseChecker.extractActualVersion(meta.tagName))
    }
}
