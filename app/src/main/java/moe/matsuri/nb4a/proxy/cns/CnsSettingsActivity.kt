package moe.matsuri.nb4a.proxy.cns

import android.os.Bundle
import android.text.InputType
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import io.nekohasekai.sagernet.ui.profile.ProfileSettingsActivity
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type

class CnsSettingsActivity : ProfileSettingsActivity<CnsBean>() {

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val fallbackIPv4 = pbm.add(PreferenceBinding(Type.Text, "fallbackIPv4"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val key = pbm.add(PreferenceBinding(Type.Text, "key"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val udp = pbm.add(PreferenceBinding(Type.Bool, "udp"))
    private val flag = pbm.add(PreferenceBinding(Type.Text, "flag"))
    private val headers = pbm.add(PreferenceBinding(Type.Text, "headers"))

    override fun createEntity() = CnsBean().applyDefaultValues()

    override fun CnsBean.init() {
        pbm.writeToCacheAll(this)
    }

    override fun CnsBean.serialize() {
        pbm.fromCacheAll(this)
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.cns_preferences)
        findPreference<EditTextPreference>(Key.SERVER_PORT)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        findPreference<EditTextPreference>("password")!!.apply {
            summaryProvider = PasswordSummaryProvider
        }
        findPreference<EditTextPreference>("headers")!!.apply {
            setOnBindEditTextListener { editText ->
                editText.isSingleLine = false
                editText.inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                editText.hint = getString(R.string.http_headers_hint)
            }
        }
    }
}
