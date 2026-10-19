"""Validate the real packaged app, not merely xcconfig source values."""
import argparse
import json
from pathlib import Path
import plistlib

parser = argparse.ArgumentParser()
parser.add_argument('bundle', type=Path)
parser.add_argument('--environment', choices=['staging', 'production', 'development'], required=True)
parser.add_argument('--api-origin')
args = parser.parse_args()
info = plistlib.loads((args.bundle / 'Info.plist').read_bytes())
environment = args.environment
api = args.api_origin if environment == 'development' else (
    'https://staging.mirabelle.cafe' if environment == 'staging' else 'https://mirabelle.cafe')
assert api, 'Development requires an explicit expected endpoint'
assert info['MirabelleEnvironment'] == environment
assert info['CFBundleIdentifier'] == f'com.mirabelle.app.ios.{environment}'
assert info['MirabelleApiOrigin'] == api
version_file = Path(__file__).resolve().parents[2] / 'gradle.properties'
release_version = next(line.split('=', 1)[1] for line in version_file.read_text().splitlines() if line.startswith('mirabelle.version='))
assert info['CFBundleShortVersionString'] == release_version, 'iOS marketing version must match shared release policy'
assert int(info['CFBundleVersion']) > 0
assert info['UIDeviceFamily'] == [1]
assert info['MinimumOSVersion'] == '18.2'
assert info['UIUserInterfaceStyle'] == 'Light'
assert isinstance(info['NSAppTransportSecurity']['NSAllowsLocalNetworking'], bool)
assert info['NSAppTransportSecurity']['NSAllowsLocalNetworking'] == (environment == 'development')
assert not info['NSAppTransportSecurity'].get('NSAllowsArbitraryLoads', False)
if environment != 'development':
    assert info['MirabelleIdentityOrigin'] == api
    assert info['MirabelleOAuthClientId'] == f'mirabelle-ios-{environment}'
    assert info['MirabelleOAuthRedirectUri'] == f'com.mirabelle.app.ios.{environment}://oauth/callback'
    assert info['CFBundleURLTypes'][0]['CFBundleURLSchemes'] == [f'com.mirabelle.app.ios.{environment}']
assert len(list(args.bundle.rglob('*.ttf'))) >= 5, 'Missing packaged fonts'
assert len(list(args.bundle.rglob('*.cvr'))) >= 3, 'Missing localized Compose strings'
assert (args.bundle / 'Assets.car').exists(), 'Missing compiled icon assets'
assert not (args.bundle / 'Frameworks' / 'ComposeApp.framework').exists(), 'Static Kotlin framework must not be embedded as a dynamic framework'
privacy = plistlib.loads((args.bundle / 'PrivacyInfo.xcprivacy').read_bytes())
assert privacy['NSPrivacyTracking'] is False
reasons = {item['NSPrivacyAccessedAPIType']: item['NSPrivacyAccessedAPITypeReasons'] for item in privacy['NSPrivacyAccessedAPITypes']}
assert 'CA92.1' in reasons['NSPrivacyAccessedAPICategoryUserDefaults']
assert 'C617.1' in reasons['NSPrivacyAccessedAPICategoryFileTimestamp']
metadata = {key: info[key] for key in ['CFBundleIdentifier', 'CFBundleDisplayName', 'CFBundleShortVersionString', 'CFBundleVersion', 'MirabelleEnvironment', 'MirabelleApiOrigin', 'MinimumOSVersion', 'UIDeviceFamily']}
print(json.dumps(metadata, indent=2))
