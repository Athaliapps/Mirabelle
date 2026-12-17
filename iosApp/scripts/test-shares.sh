#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p ../build/ios-tests
swiftc -module-cache-path ../build/ios-tests/modules ShareCore/ShareInbox.swift iosApp/Video/MovieWriter.swift tests/ShareTests.swift -o ../build/ios-tests/shares
../build/ios-tests/shares
