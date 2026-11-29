import asyncio
import json
import os
from pathlib import Path

from playwright.async_api import Error, async_playwright

from collector.config import BrowserSettings
from collector.util.errors import CollectorPaused
from collector.util.events import Events


def chrome_user_data_dir() -> Path:
    return Path(os.environ.get("LOCALAPPDATA", str(Path.home() / "AppData/Local"))) / "Google/Chrome/User Data"


def detect_profiles(user_data_dir: Path | None = None) -> list[dict]:
    """Read only profile directory/name metadata; never open Cookies/Login Data/Preferences."""
    root = user_data_dir or chrome_user_data_dir()
    profiles = {}
    try:
        data = json.loads((root / "Local State").read_text(encoding="utf-8"))
        for directory, info in data.get("profile", {}).get("info_cache", {}).items():
            profiles[directory] = {"profileDirectory": directory, "displayName": info.get("name"), "userDataDir": str(root)}
    except (FileNotFoundError, PermissionError, json.JSONDecodeError):
        pass
    try:
        for path in root.iterdir():
            if path.is_dir() and (path.name == "Default" or path.name.startswith("Profile ")):
                profiles.setdefault(path.name, {"profileDirectory": path.name, "displayName": None, "userDataDir": str(root)})
    except (FileNotFoundError, PermissionError):
        pass
    return list(profiles.values())


class ChromeBrowser:
    def __init__(self, settings: BrowserSettings, events: Events):
        self.settings = settings
        self.events = events
        self.playwright = None
        self.context = None

    async def __aenter__(self):
        # Chrome >=136 does not allow remote automation of its default data directory.
        if self.settings.user_data_dir.resolve() == chrome_user_data_dir().resolve():
            raise CollectorPaused("CHROME_DEFAULT_PROFILE_UNSUPPORTED: configure a dedicated user_data_dir and log in manually; no cookies will be copied")
        self.playwright = await async_playwright().start()
        try:
            while True:
                try:
                    self.context = await self.playwright.chromium.launch_persistent_context(
                        user_data_dir=str(self.settings.user_data_dir),
                        channel=self.settings.channel,
                        headless=self.settings.headless,
                        args=[f"--profile-directory={self.settings.profile_directory}"],
                        timeout=self.settings.navigation_timeout_ms,
                    )
                    self.context.set_default_navigation_timeout(self.settings.navigation_timeout_ms)
                    return self
                except Error as exc:
                    message = str(exc).lower()
                    if any(word in message for word in ("singleton", "processsingleton", "user data directory is already in use", "profile in use", "opening in existing browser session", "profile appears to be in use", "chrome is already running")):
                        self.events.emit("CHROME_PROFILE_IN_USE")
                        if self.settings.headless:
                            raise CollectorPaused("CHROME_PROFILE_IN_USE") from None
                        try:
                            await asyncio.to_thread(input, "Please close Chrome using this profile, then press Enter to retry.\n")
                        except EOFError:
                            raise CollectorPaused("CHROME_PROFILE_IN_USE: close the dedicated Chrome window and rerun") from None
                    else:
                        # The Playwright error can include command lines and paths; do not log it.
                        raise CollectorPaused("CHROME_LAUNCH_FAILED: check Chrome installation, profile locks, and browser policies") from None
        except BaseException:
            await self.playwright.stop()
            self.playwright = None
            raise

    async def __aexit__(self, *args):
        if self.context:
            await self.context.close()
        if self.playwright:
            await self.playwright.stop()
