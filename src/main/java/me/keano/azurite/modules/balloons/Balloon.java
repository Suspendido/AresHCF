package me.keano.azurite.modules.balloons;

import lombok.Getter;
import net.minecraft.server.v1_8_R3.EnumParticle;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author RodriDevs © 2025
 * Date: 27/9/2025
 * Project: Ares
 */

@Getter
public final class Balloon {

    private final String id;
    private final String displayName;
    private final ItemStack menuIcon;
    private final ItemStack templateItem;
    private final String texture;
    private final List<String> description;
    private final Map<PotionEffectType, Integer> effects;
    private final Particles particles;
    private final boolean glow;

    public Balloon(String id,
                   String displayName,
                   ItemStack menuIcon,
                   ItemStack templateItem,
                   String texture,
                   List<String> description,
                   Map<PotionEffectType, Integer> effects,
                   Particles particles,
                   boolean glow) {
        this.id = id;
        this.displayName = displayName;
        this.menuIcon = menuIcon;
        this.templateItem = templateItem;
        this.texture = texture;
        this.description = description == null ? Collections.emptyList() : Collections.unmodifiableList(description);
        this.effects = effects == null ? Collections.emptyMap() : Collections.unmodifiableMap(effects);
        this.particles = particles;
        this.glow = glow;
    }

    public ItemStack createMenuIcon() {
        return menuIcon.clone();
    }

    public ItemStack createTemplateItem() {
        return templateItem.clone();
    }

    @Getter
    public static final class Particles {
        private final boolean enabled;
        private final EnumParticle type;
        private final float red;
        private final float green;
        private final float blue;
        private final float size;

        public Particles(boolean enabled, EnumParticle type, float red, float green, float blue, float size) {
            this.enabled = enabled;
            this.type = type;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.size = size;
        }
    }
}
