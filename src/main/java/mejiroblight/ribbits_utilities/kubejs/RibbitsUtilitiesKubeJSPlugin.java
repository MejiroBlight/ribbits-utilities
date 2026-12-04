package mejiroblight.ribbits_utilities.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;

public final class RibbitsUtilitiesKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void registerBindings(BindingRegistry registry) {
        registry.add("RibbitsUtilitiesConfig", RibbitsUtilitiesKubeJS.class);
    }
}
