# BranchWorld: build, run, and run as a first launch on each platform.
#
#   make <platform>          build and run with the saves already on that platform
#   make <platform>-fresh    build and run as a brand-new player (opening film, showcase island, first-world tour)
#
# Fresh runs never touch your own saves on Desktop and Web (they use a throwaway folder or browser profile under
# build/fresh). On Android and iOS a fresh run DELETES the app's data on that emulator or simulator.

.DEFAULT_GOAL := help
.PHONY: help build desktop desktop-fresh android android-fresh android-device ios ios-fresh ios-sim web web-fresh \
	clean-fresh

GRADLE     := ./gradlew
FRESH_DIR  := $(CURDIR)/build/fresh

# Android: set ANDROID_SERIAL to pick a device when more than one is connected.
ANDROID_SDK ?= $(HOME)/Library/Android/sdk
ADB         ?= $(ANDROID_SDK)/platform-tools/adb
EMULATOR    ?= $(ANDROID_SDK)/emulator/emulator
AVD         ?= Pixel_9
APP_ID      := id.branchworld.game
APK         := androidApp/build/outputs/apk/debug/androidApp-debug.apk

# iOS simulator, by its exact name in `xcrun simctl list devices`.
SIM         ?= iPhone 18 Pro
IOS_DERIVED := build/ios
IOS_APP     := $(IOS_DERIVED)/Build/Products/Debug-iphonesimulator/BranchWorld.app
OPEN_PAREN  := (
SIM_UDID     = $(shell xcrun simctl list devices available | grep -F "$(SIM) $(OPEN_PAREN)" | head -1 | grep -oE '[0-9A-F-]{36}')
# Read from the built app inside a recipe, after the build: Config.xcconfig appends TEAM_ID to it.
IOS_BUNDLE   = "$$(/usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "$(IOS_APP)/Info.plist")"

# Web: the fresh run serves the production build here and opens it in a new, empty Chrome profile.
WEB_PORT    ?= 8765
WEB_DIST    := webApp/build/dist/js/productionExecutable

help:
	@echo "BranchWorld"
	@echo "  make build            build Desktop, Android (debug APK), Web and the iOS simulator app"
	@echo "  make desktop          run Desktop with your saves"
	@echo "  make desktop-fresh    run Desktop as a new player (saves in build/fresh/desktop)"
	@echo "  make android          install and launch on the emulator or device (boots AVD=$(AVD) if none)"
	@echo "  make android-fresh    same, after clearing the app's data (deletes its worlds on that device)"
	@echo "  make ios              build, install and launch on SIM=\"$(SIM)\""
	@echo "  make ios-fresh        same, after uninstalling the app (deletes its worlds on that simulator)"
	@echo "  make web              development server with live reload, in your browser"
	@echo "  make web-fresh        production build on http://localhost:$(WEB_PORT) in a new, empty Chrome profile"
	@echo "  make clean-fresh      delete the throwaway Desktop and Web data"

build:
	$(GRADLE) :desktopApp:assemble :androidApp:assembleDebug :webApp:jsBrowserDistribution
	xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
		-destination 'platform=iOS Simulator,name=$(SIM)' -derivedDataPath $(IOS_DERIVED) -quiet build

# --- Desktop -----------------------------------------------------------------------------------------------------

desktop:
	$(GRADLE) :desktopApp:run

desktop-fresh:
	rm -rf "$(FRESH_DIR)/desktop"
	$(GRADLE) :desktopApp:run -Pbranchworld.dataDir="$(FRESH_DIR)/desktop"

# --- Android -----------------------------------------------------------------------------------------------------

android-device:
	@if ! "$(ADB)" get-state >/dev/null 2>&1; then \
		echo "No device: booting the $(AVD) emulator"; \
		nohup "$(EMULATOR)" -avd $(AVD) >/dev/null 2>&1 & \
		"$(ADB)" wait-for-device; \
		until [ "$$("$(ADB)" shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done; \
	fi

android: android-device
	$(GRADLE) :androidApp:assembleDebug
	"$(ADB)" install -r $(APK)
	"$(ADB)" shell am start -W -n $(APP_ID)/.MainActivity

android-fresh: android-device
	$(GRADLE) :androidApp:assembleDebug
	"$(ADB)" install -r $(APK)
	"$(ADB)" shell pm clear $(APP_ID)
	"$(ADB)" shell am start -W -n $(APP_ID)/.MainActivity

# --- iOS simulator -----------------------------------------------------------------------------------------------

ios-sim:
	@test -n "$(SIM_UDID)" || { echo "No available simulator named \"$(SIM)\" (set SIM=...)"; exit 1; }
	@xcrun simctl boot $(SIM_UDID) 2>/dev/null || true
	@# Shows the simulator's window where Xcode ships the Simulator app; installing and launching need only simctl.
	@open -b com.apple.iphonesimulator 2>/dev/null || true

ios: ios-sim
	xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
		-destination 'platform=iOS Simulator,id=$(SIM_UDID)' -derivedDataPath $(IOS_DERIVED) -quiet build
	xcrun simctl install $(SIM_UDID) "$(IOS_APP)"
	xcrun simctl launch $(SIM_UDID) $(IOS_BUNDLE)

ios-fresh: ios-sim
	xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
		-destination 'platform=iOS Simulator,id=$(SIM_UDID)' -derivedDataPath $(IOS_DERIVED) -quiet build
	-xcrun simctl uninstall $(SIM_UDID) $(IOS_BUNDLE)
	xcrun simctl install $(SIM_UDID) "$(IOS_APP)"
	xcrun simctl launch $(SIM_UDID) $(IOS_BUNDLE)

# --- Web ---------------------------------------------------------------------------------------------------------

web:
	$(GRADLE) :webApp:jsBrowserDevelopmentRun

web-fresh:
	$(GRADLE) :webApp:jsBrowserDistribution
	rm -rf "$(FRESH_DIR)/chrome"
	@echo "Serving $(WEB_DIST) on http://localhost:$(WEB_PORT) (Ctrl-C to stop)"
	@( sleep 1; open -na "Google Chrome" --args --user-data-dir="$(FRESH_DIR)/chrome" --no-first-run \
		--no-default-browser-check "http://localhost:$(WEB_PORT)/" ) &
	python3 -m http.server $(WEB_PORT) --bind 127.0.0.1 --directory $(WEB_DIST)

clean-fresh:
	rm -rf "$(FRESH_DIR)"
