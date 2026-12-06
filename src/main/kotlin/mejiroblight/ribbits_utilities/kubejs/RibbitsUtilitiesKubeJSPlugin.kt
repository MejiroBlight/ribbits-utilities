package mejiroblight.ribbits_utilities.kubejs

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin
import dev.latvian.mods.kubejs.script.BindingRegistry

class RibbitsUtilitiesKubeJSPlugin : KubeJSPlugin {
    override fun registerBindings(registry: BindingRegistry) {
        registry.add("RibbitsUtilitiesConfig", RibbitsUtilitiesKubeJS::class.java)
    }
}
