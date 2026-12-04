import unittest
from verify_apk_permissions import validate

class PermissionPolicyTest(unittest.TestCase):
    def test_clean(self):
        validate("package: com.mailvori.android\n")
    def test_androidx(self):
        validate("package: com.mailvori.android\nuses-permission: name='com.mailvori.android.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'\n")
    def test_reject(self):
        for output in ("", "package: other", "package: com.mailvori.android\nuses-permission: name='android.permission.INTERNET'", "package: com.mailvori.android\nuses-permission-sdk-23: name='android.permission.CAMERA'", "package: com.mailvori.android\nunknown output"):
            with self.subTest(output=output), self.assertRaises(ValueError):
                validate(output)

if __name__ == "__main__":
    unittest.main()
