package com.nickax.aFKZonePlus.afk;

import com.nickax.nexus.api.text.TextFormat;
import org.bukkit.Sound;

import java.util.List;

/**
 * Immutable snapshot of the AFK reward settings, rebuilt from config on reload.
 * Message text is no longer held here; the reward/countdown action bars are resolved
 * from the localized {@code lang} bundles by their keys.
 *
 * @param worlds         enabled AFK world names
 * @param vipPermission  permission that accrues currency outside AFK worlds
 * @param rewardInterval seconds between rewards
 * @param rewardAmount   currency granted per reward
 * @param format         message format dialect applied to the localized templates
 * @param soundEnabled   whether the reward sound plays
 * @param sound          the reward sound, or {@code null} when disabled
 * @param soundVolume    reward sound volume
 * @param soundPitch     reward sound pitch
 */
public record AFKSettings(List<String> worlds, String vipPermission, int rewardInterval, int rewardAmount, TextFormat format, boolean soundEnabled, Sound sound, float soundVolume, float soundPitch) {
}
