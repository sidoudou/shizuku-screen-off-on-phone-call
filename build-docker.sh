#!/bin/bash

# Build Android app using Docker (no SDK installation required)

set -e

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"

echo "=== Building Screen Off On Phone Call ==="
echo "Project directory: $PROJECT_DIR"

# Clean old gradle cache in project to avoid permission issues
rm -rf "$PROJECT_DIR/.gradle" 2>/dev/null || true

# Create gradle cache directory
mkdir -p "$HOME/.gradle-docker"

# Use thyrlian/android-sdk - a well-maintained Android SDK Docker image
docker run --rm \
    -v "$PROJECT_DIR":/project \
    -v "$HOME/.gradle-docker":/root/.gradle \
    -w /project \
    thyrlian/android-sdk:latest \
    bash -c "
        echo '=== Environment ===' && \
        java -version && \
        echo 'ANDROID_HOME:' \$ANDROID_HOME && \
        echo '=== Accept licenses ===' && \
        yes | sdkmanager --licenses > /dev/null 2>&1 || true && \
        echo '=== Install SDK components ===' && \
        sdkmanager 'platforms;android-34' 'build-tools;34.0.0' > /dev/null 2>&1 || true && \
        echo '=== Building ===' && \
        bash ./gradlew :app:assembleDebug --no-daemon --stacktrace
    "

echo ""
echo "=== Build complete! ==="
echo "APK location: $PROJECT_DIR/app/build/outputs/apk/debug/app-debug.apk"
