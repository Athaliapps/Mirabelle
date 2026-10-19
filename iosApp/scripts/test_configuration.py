"""Exercise the actual Xcode preflight without invoking Gradle."""
import os
from pathlib import Path
import subprocess
import unittest

SCRIPT = Path(__file__).with_name('build-framework.sh')

class ConfigurationTests(unittest.TestCase):
    def run_config(self, environment='staging', **overrides):
        origin = 'https://staging.mirabelle.cafe' if environment == 'staging' else 'https://mirabelle.cafe'
        configuration = dict(os.environ, MIRABELLE_ENVIRONMENT=environment,
            MIRABELLE_API_ORIGIN=origin, MIRABELLE_IDENTITY_ORIGIN=origin,
            MIRABELLE_OAUTH_CLIENT_ID=f'mirabelle-ios-{environment}',
            MIRABELLE_OAUTH_REDIRECT_URI=f'com.mirabelle.app.ios.{environment}://oauth/callback',
            PRODUCT_BUNDLE_IDENTIFIER=f'com.mirabelle.app.ios.{environment}',
            MIRABELLE_LOCAL_NETWORKING='0', CONFIGURATION='Release',
            OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED='YES')
        configuration.update(overrides)
        return subprocess.run([str(SCRIPT)], env=configuration, capture_output=True, text=True)

    def test_hosted_environments(self):
        for environment in ('staging', 'production'):
            self.assertEqual(0, self.run_config(environment).returncode)

    def test_wrong_origin_callback_or_bundle_fails_before_gradle(self):
        for values in [dict(MIRABELLE_API_ORIGIN='http://localhost:8081'),
            dict(MIRABELLE_IDENTITY_ORIGIN='https://staging.mirabelle.cafe.evil.test'),
            dict(MIRABELLE_OAUTH_CLIENT_ID='mirabelle-android-staging'),
            dict(MIRABELLE_OAUTH_REDIRECT_URI='com.mirabelle.app.ios.production://oauth/callback'),
            dict(PRODUCT_BUNDLE_IDENTIFIER='com.mirabelle.app.ios.production'),
            dict(MIRABELLE_LOCAL_NETWORKING='1')]:
            self.assertNotEqual(0, self.run_config(**values).returncode, values)

    def test_development_requires_debug_and_explicit_endpoint(self):
        self.assertNotEqual(0, self.run_config('development').returncode)
        self.assertNotEqual(0, self.run_config('development', CONFIGURATION='Debug', MIRABELLE_API_ORIGIN='').returncode)
        self.assertEqual(0, self.run_config('development', CONFIGURATION='Debug', MIRABELLE_API_ORIGIN='http://192.168.1.2:8081').returncode)

    def test_unknown_environment_fails(self):
        self.assertNotEqual(0, self.run_config('unknown').returncode)

if __name__ == '__main__':
    unittest.main()
