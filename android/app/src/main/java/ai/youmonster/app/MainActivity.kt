package ai.youmonster.app

import android.os.Bundle
import com.getcapacitor.BridgeActivity

/**
 * you MONSTER — MainActivity.
 *
 * Registrerar den egna Capacitor-pluginen (YouMonster) innan bryggan startas,
 * så att window.Capacitor.Plugins.YouMonster finns i webbkoden.
 */
class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(YouMonsterPlugin::class.java)
        super.onCreate(savedInstanceState)
    }
}
