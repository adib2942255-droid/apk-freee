package app.shilex.android.tools

import android.content.Intent
import android.net.Uri
import app.shilex.android.Branding
import com.example.BuildConfig
import app.shilex.android.control.ControlRules
import app.shilex.android.control.ControlService
import app.shilex.android.control.ScreenText
import app.shilex.android.data.Settings
import kotlinx.coroutines.delay
import org.json.JSONObject

data class InstalledApp(val label: String, val packageName: String)

data class AppSearchResult(
    val matches: List<InstalledApp>,
    val matchedByNickname: Boolean = false,
    val resolvedQuery: String = "",
)

/**
 * Dynamic app-name matching with shorthand/nickname resolution and alternative discovery.
 * Pure so it is unit-tested.
 */
object AppMatch {
    private val SHORTHANDS = mapOf(
        "browser" to listOf("chrome", "firefox", "edge", "samsung internet", "brave", "opera"),
        "web" to listOf("chrome", "samsung internet", "firefox"),
        "notepad" to listOf("keep", "notes", "samsung notes", "colornote", "notion", "docs"),
        "notes" to listOf("keep", "samsung notes", "notes", "colornote"),
        "gallery" to listOf("photos", "gallery", "google photos"),
        "photos" to listOf("photos", "gallery"),
        "store" to listOf("google play store", "play store", "galaxy store"),
        "play store" to listOf("google play store", "play store"),
        "mail" to listOf("gmail", "outlook", "mail"),
        "email" to listOf("gmail", "outlook", "email"),
        "music" to listOf("youtube music", "spotify", "music"),
        "video" to listOf("youtube", "vlc", "mx player"),
        "map" to listOf("maps", "google maps"),
        "maps" to listOf("maps", "google maps"),
        "calc" to listOf("calculator"),
        "cam" to listOf("camera"),
        "msg" to listOf("messages", "whatsapp"),
        "message" to listOf("messages", "whatsapp"),
    )

    fun find(query: String, apps: List<InstalledApp>): List<InstalledApp> {
        val q = query.lowercase().trim().removeSuffix(" app")
        if (q.isEmpty()) return emptyList()
        val tiers = listOf<(String) -> Boolean>({ it == q }, { it.startsWith(q) }, { q in it })
        for (matches in tiers) {
            val found = apps.filter { matches(it.label.lowercase().trim()) }.distinctBy { it.packageName }
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    /** Finds direct matches first; if missing, maps shorthands/nicknames to installed alternatives. */
    fun findWithAlternatives(query: String, apps: List<InstalledApp>): AppSearchResult {
        val direct = find(query, apps)
        if (direct.isNotEmpty()) return AppSearchResult(direct, matchedByNickname = false, resolvedQuery = query)

        val clean = query.lowercase().trim().removeSuffix(" app")
        val aliases = SHORTHANDS[clean]
            ?: SHORTHANDS.entries.firstOrNull { (k, _) -> k in clean }?.value
            ?: emptyList()
        for (candidate in aliases) {
            val found = find(candidate, apps)
            if (found.isNotEmpty()) {
                return AppSearchResult(found, matchedByNickname = true, resolvedQuery = candidate)
            }
        }
        return AppSearchResult(emptyList(), matchedByNickname = false, resolvedQuery = query)
    }
}

/** Opening, installing, and uninstalling apps with dynamic alternative suggestions. */
object AppTools {
    fun all(): List<PhoneTool> = listOf(OpenApp, InstallApp, UninstallApp)

    private object OpenApp : PhoneTool {
        override val name = "open_app"

        override fun declaration() = Schema.function(
            name,
            if (BuildConfig.AI_SCREEN_CONTROL) {
                "Opens an installed app by name or nickname (browser, notes, gallery, mail). Returns screen when control is active."
            } else {
                "Opens an installed app by name."
            },
            Schema.string("name", "App name or nickname as the user said it, e.g. WhatsApp, Instagram, Notepad, Browser.", required = true),
            Schema.boolean("confirmed", "Set true after the user confirms opening a suggested alternative app."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val requested = args.text("name")
            val confirmed = args.optBoolean("confirmed", false)
            if (requested.equals("settings", ignoreCase = true) || requested.equals("device settings", ignoreCase = true)) {
                val settingsIntent = Intent(android.provider.Settings.ACTION_SETTINGS)
                return host.openApp(settingsIntent, "Settings", "Opening Settings.")
            }
            val pm = host.context.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(launcher, 0).map {
                InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName)
            }
            val result = AppMatch.findWithAlternatives(requested, apps)
            val matches = result.matches
            if (matches.isEmpty()) {
                return Results.failed(
                    "not_found",
                    "No app matching '$requested' is installed. You can offer to search/install it on Play Store via install_app.",
                )
            }
            if (result.matchedByNickname && !confirmed) {
                val topLabels = matches.take(4).map { it.label }
                return Results.ask(
                    "'$requested' isn't installed by that exact name. Installed alternative(s): ${topLabels.joinToString(", ")}. Ask the user to confirm before opening.",
                    topLabels,
                )
            }
            val app = when {
                matches.size > 1 -> return Results.ask("Several apps match. Ask which.", matches.take(6).map { it.label })
                else -> matches.single()
            }
            val intent = pm.getLaunchIntentForPackage(app.packageName)
                ?: return Results.failed("no_launch", "${app.label} can't be opened from outside.")
            return openAndRead(host, intent, app, "Opened ${app.label}.")
                ?: host.openApp(intent, app.label, "${app.label} will open after you speak.")
        }
    }

    private object InstallApp : PhoneTool {
        override val name = "install_app"

        override fun declaration() = Schema.function(
            name,
            "Opens Google Play Store to install a requested app or utility.",
            Schema.string("app_name", "Name or package of the app to install.", required = true),
            Schema.boolean("confirmed", "True once the user approved installing an app."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val appName = args.text("app_name")
            if (appName.isEmpty()) return Results.failed("empty_name", "Ask which app to install.")
            val settings = Settings(host.context)
            val authorized = settings.oneTimeInstallPermission || settings.persistentMasterPermission || args.optBoolean("confirmed", false)
            if (!authorized) {
                return Results.ask(
                    "Install permission is not yet enabled in Settings. Ask the user to confirm installing $appName (or enable One-Time Install Permission in Settings).",
                    listOf("Yes, install $appName", "Cancel"),
                )
            }
            val queryUri = Uri.parse("market://search?q=${Uri.encode(appName)}")
            val playIntent = Intent(Intent.ACTION_VIEW, queryUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return host.openApp(playIntent, "Play Store ($appName)", "Opening Google Play Store for $appName.")
        }
    }

    private object UninstallApp : PhoneTool {
        override val name = "uninstall_app"

        override fun declaration() = Schema.function(
            name,
            "Requests Android to uninstall a specific non-system app by name after user confirmation.",
            Schema.string("name", "Installed app name to uninstall.", required = true),
            Schema.boolean("confirmed", "True only if user clearly confirmed uninstalling it."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val requested = args.text("name")
            val settings = Settings(host.context)
            val confirmed = args.optBoolean("confirmed", false) || settings.persistentMasterPermission
            if (!confirmed) {
                return Results.ask("Ask the user to confirm uninstalling '$requested' before proceeding.", listOf("Yes, uninstall", "Cancel"))
            }
            val pm = host.context.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(launcher, 0).map {
                InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName)
            }
            val match = AppMatch.find(requested, apps).firstOrNull()
                ?: return Results.failed("not_found", "Could not find installed app named '$requested'.")
            if (match.packageName == host.context.packageName || ControlRules.blocked(match.packageName)) {
                return Results.failed("protected", "${match.label} is a protected app and cannot be uninstalled by voice.")
            }
            val deleteIntent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${match.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return host.openApp(deleteIntent, "Uninstall ${match.label}", "Opening Android uninstall prompt for ${match.label}.")
        }
    }

    suspend fun openAndRead(host: ToolHost, intent: Intent, app: InstalledApp, done: String): JSONObject? {
        if (!BuildConfig.AI_SCREEN_CONTROL) return null
        val control = ControlService.instance?.takeIf { !it.overlay.stopped } ?: return null
        val started = host.startNow(intent, app.label, done)
        if (started.optString("status") != "done") return started
        if (!control.waitFor(app.packageName, OPEN_WAIT_MS)) {
            return Results.done("$done ${app.label} is still loading. Call ui_read in a moment.")
        }
        delay(SETTLE_MS)
        control.overlay.showActive()
        if (ControlRules.blocked(app.packageName)) {
            return Results.done("Opened ${app.label}. ${Branding.ASSISTANT_NAME} doesn't read or touch this app; the user takes it from here.")
        }
        val snap = control.snapshot() ?: return Results.done(done)
        return Results.done("$done Screen now:\n" + ScreenText.describe(snap.appLabel, snap.elements, snap.more))
    }

    private const val OPEN_WAIT_MS = 6_000L
    private const val SETTLE_MS = 800L
}
