#!/bin/bash
# Builds an unsigned KPPay.ipa for sideloading (Sideloadly, AltStore, etc.).
# Run on a Mac with Xcode installed:  ./build-ipa.sh
set -euo pipefail
cd "$(dirname "$0")"

rm -rf build
xcodebuild \
  -project KPPay.xcodeproj \
  -target KPPay \
  -configuration Release \
  -sdk iphoneos \
  SYMROOT="$PWD/build/sym" \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  build

mkdir -p build/Payload
cp -R build/sym/Release-iphoneos/KPPay.app build/Payload/
(cd build && zip -qry KPPay.ipa Payload)

echo ""
echo "Done: $(pwd)/build/KPPay.ipa"
