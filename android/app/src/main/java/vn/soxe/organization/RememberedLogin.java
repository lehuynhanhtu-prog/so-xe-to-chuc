package vn.soxe.organization;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * "Ghi nhớ đăng nhập trên máy này": tên đăng nhập và mật khẩu đã mã hóa AES-GCM bằng khóa trong
 * Android Keystore (khóa không xuất ra khỏi thiết bị). Mở app là tự đăng nhập; "Đăng xuất" xóa hết.
 * Khác với đăng nhập vân tay (BiometricVault), khóa này không đòi xác thực sinh trắc mỗi lần dùng.
 */
final class RememberedLogin {
    private static final String KEY = "soxe-remembered-login", USER = "rememberUser", IV = "rememberIv", DATA = "rememberData";
    private final SharedPreferences prefs;

    RememberedLogin(SharedPreferences prefs) { this.prefs = prefs; }

    boolean exists() { return !prefs.getString(USER, "").isEmpty() && !prefs.getString(DATA, "").isEmpty(); }
    String username() { return prefs.getString(USER, ""); }

    /** Lưu; nếu Keystore lỗi thì không lưu mật khẩu (trả về false) nhưng không làm hỏng đăng nhập. */
    boolean save(String username, String password) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] data = cipher.doFinal(password.getBytes(StandardCharsets.UTF_8));
            prefs.edit().putString(USER, username)
                    .putString(IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .putString(DATA, Base64.encodeToString(data, Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception error) {
            clear();
            return false;
        }
    }

    /** Mật khẩu đã lưu, hoặc chuỗi rỗng nếu không có/không giải mã được. */
    String password() {
        if (!exists()) return "";
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(prefs.getString(IV, ""), Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(prefs.getString(DATA, ""), Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception error) {
            clear();
            return "";
        }
    }

    void clear() { prefs.edit().remove(USER).remove(IV).remove(DATA).apply(); }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY)) return ((KeyStore.SecretKeyEntry) store.getEntry(KEY, null)).getSecretKey();
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return generator.generateKey();
    }
}
