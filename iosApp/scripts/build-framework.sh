#!/bin/sh
set -eu
case "$MIRABELLE_ENVIRONMENT" in
  staging|production)
    if [ "$MIRABELLE_ENVIRONMENT" = staging ]; then expected=https://staging.mirabelle.cafe; else expected=https://mirabelle.cafe; fi
    [ "$MIRABELLE_API_ORIGIN" = "$expected" ] && [ "$MIRABELLE_IDENTITY_ORIGIN" = "$expected" ] || { echo "error: Hosted iOS origins must match the selected environment"; exit 1; }
    [ "$MIRABELLE_OAUTH_CLIENT_ID" = "mirabelle-ios-$MIRABELLE_ENVIRONMENT" ] && [ "$MIRABELLE_OAUTH_REDIRECT_URI" = "com.mirabelle.app.ios.$MIRABELLE_ENVIRONMENT://oauth/callback" ] || { echo "error: Invalid iOS OAuth configuration"; exit 1; }
    [ "$PRODUCT_BUNDLE_IDENTIFIER" = "com.mirabelle.app.ios.$MIRABELLE_ENVIRONMENT" ] || { echo "error: Bundle identity does not match environment"; exit 1; }
    [ "$MIRABELLE_LOCAL_NETWORKING" = 0 ] || { echo "error: Hosted builds must disable local networking"; exit 1; }
    ;;
  development)
    [ "$CONFIGURATION" = Debug ] && [ -n "$MIRABELLE_API_ORIGIN" ] || { echo "error: Development endpoint must be explicit and Debug only"; exit 1; }
    ;;
  *) echo "error: Missing iOS environment"; exit 1 ;;
esac
[ "${OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED:-NO}" = YES ] && exit 0
if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 21+ 2>/dev/null || true)
  [ -n "$JAVA_HOME" ] || { echo "error: Set JAVA_HOME to a JDK 21 or newer before opening Xcode"; exit 1; }
  export JAVA_HOME
fi
cd "$SRCROOT/.."
exec ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode
