package dev.luka.launcher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Curated, SHA-512-verified Fabric performance mod stacks and Apple Silicon M4 configs for modern Minecraft
 * versions (1.21.11 and 26.4). For 1.21.11 this augments luka's official manifest (luka-1.21.11, subframe-1.21.11,
 * VulkanMod-luka); for 26.4 it provides a full standalone release stack plus Mojang's native Vulkan backend flags.
 */
final class ModernPerformancePack {
  private ModernPerformancePack() {}

  static boolean hasBuiltIn(GameVersion v) {
    return v == GameVersion.V1_21_11 || v == GameVersion.V26_4;
  }

  /**
   * Merges our verified performance stack into an upstream manifest section (or creates one from scratch when
   * upstream does not list this version yet, such as 26.4).
   */
  @SuppressWarnings("unchecked")
  static Map<String, Object> mergeOrBuildSection(GameVersion v, Map<String, Object> upstream) {
    if (!hasBuiltIn(v)) return upstream;
    Map<String, Object> out = new LinkedHashMap<>();
    if (upstream != null && !upstream.isEmpty()) out.putAll(upstream);

    if (str(out.get("fabricLoader")).isEmpty()) out.put("fabricLoader", v.fabricLoader);

    List<Object> mods = copyList(out.get("mods"));
    List<Object> deps = copyList(out.get("dependencies"));
    Map<String, Object> renderers = copyMap(out.get("renderers"));
    List<Object> normal = copyList(renderers.get("normal"));
    List<Object> vulkan = copyList(renderers.get("vulkan"));
    Map<String, Object> gameArgs = copyMap(out.get("gameArgs"));

    if (v == GameVersion.V1_21_11) {
      // Strip upstream SubFrame recording tool, MiniHUD/MaLiLib (unwanted tiny top-left coords), and legacy luka-1.21.11
      removeByPrefix(mods, "subframe-");
      removeByPrefix(mods, "luka-1.21.11-");
      removeByPrefix(mods, "minihud-");
      removeByPrefix(deps, "malilib-");

      // Renderer-agnostic performance & smoothness mods (safe on BOTH Sodium/OpenGL and VulkanMod)
      addIfMissing(deps, "fabric-api-", mod(
          "fabric-api-0.141.7+1.21.11.jar",
          "https://cdn.modrinth.com/data/P7dR8mSH/versions/aBAd8A8F/fabric-api-0.141.7%2B1.21.11.jar",
          "23758d496268e905b228311dd61fe1c5409323f5ae703d618bce47f50553d1bd882aec218a831079ebf98702646a5f1e12a2c50746a6a1e04c0ddccd8f267487"));
      addIfMissing(mods, "lithium-fabric-", mod(
          "lithium-fabric-0.21.4+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/gvQqBUqZ/versions/Ow7wA0kG/lithium-fabric-0.21.4%2Bmc1.21.11.jar",
          "f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94"));
      addIfMissing(mods, "ferritecore-", mod(
          "ferritecore-8.2.0-fabric.jar",
          "https://cdn.modrinth.com/data/uXXizFIs/versions/Ii0gP3D8/ferritecore-8.2.0-fabric.jar",
          "3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869"));
      addIfMissing(mods, "entityculling-", mod(
          "entityculling-fabric-1.12.3-mc1.21.11.jar",
          "https://cdn.modrinth.com/data/NNAgCjsB/versions/TEVSrwME/entityculling-fabric-1.12.3-mc1.21.11.jar",
          "9a69ae25c533997be328954819393c58ec33682f9d3d0eae5fe006753542e1708e8146298a800170a27c128444d434479e5d97963be66fee30131ed47e04dbdf"));
      addIfMissing(mods, "krypton-", mod(
          "krypton-0.2.10.jar",
          "https://cdn.modrinth.com/data/fQEb0iXm/versions/O9LmWYR7/krypton-0.2.10.jar",
          "4dcd7228d1890ddfc78c99ff284b45f9cf40aae77ef6359308e26d06fa0d938365255696af4cc12d524c46c4886cdcd19268c165a2bf0a2835202fe857da5cab"));
      addIfMissing(mods, "badoptimizations-", mod(
          "BadOptimizations-3.0.1-1.21.10-11.jar",
          "https://cdn.modrinth.com/data/g96Z4WVZ/versions/v0MMPMmh/BadOptimizations-3.0.1-1.21.10-11.jar",
          "e1161262f2e71f5c0a951fc9a95c72e960710f59ae89f5732351a7268fd83ac8315a5448241852fcbd2796e114a9b21473e72e72b6e94a98fe7d5262cd09d02b"));
      addIfMissing(mods, "scalablelux-", mod(
          "ScalableLux-0.1.6+fabric.c25518a-all.jar",
          "https://cdn.modrinth.com/data/Ps1zyz6x/versions/PV9KcrYQ/ScalableLux-0.1.6%2Bfabric.c25518a-all.jar",
          "729515c1e75cf8d9cd704f12b3487ddb9664cf9928e7b85b12289c8fbbc7ed82d0211e1851375cbd5b385820b4fedbc3f617038fff5e30b302047b0937042ae7"));
      addIfMissing(mods, "threadtweak-", mod(
          "threadtweak-fabric-0.1.8+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/vSEH1ERy/versions/9t60vZ1h/threadtweak-fabric-0.1.8%2Bmc1.21.11.jar",
          "cab444eaecaa108b0d00eea9aa29415c4e2664ba64de3eedba3f63228686bc2d334f7de06bda22367244cfa0a4b21b7788e924108eef04bfe077bceff1c4b34e"));
      addIfMissing(mods, "noisiumed-", mod(
          "noisiumed-fabric-3.1.1+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/M8MasaZG/versions/zSbrriHA/noisiumed-fabric-3.1.1%2Bmc1.21.11.jar",
          "d26a997756bc8682d6e9ed7301cbdd29f195cc1b942c322f5ae6cdf33aab6d76ddf5a62cd937816abf927360ffe8fda5923d351e435af5520731b8124a63b5a7"));

      // PvP, QoL & Survival mods for 1.21.11 (work on both Sodium/OpenGL and VulkanMod)
      removeByPrefix(mods, "jade-");
      addIfMissing(mods, "appleskin-", mod(
          "appleskin-fabric-mc1.21.11-3.0.8.jar",
          "https://cdn.modrinth.com/data/EsAfCjCV/versions/59ti1rvg/appleskin-fabric-mc1.21.11-3.0.8.jar",
          "d32206cb8d6fac7f0b579f7269203135777283e1639ccb68f8605e9f5469b5b54305fd36ba82c64b48b89ae4f1a38501bfb5827284520c3ec622d95edcfa34de"));
      addIfMissing(mods, "shulkerboxtooltip-", mod(
          "shulkerboxtooltip-fabric-5.2.16+1.21.11.jar",
          "https://cdn.modrinth.com/data/2M01OLQq/versions/rZovgkWT/shulkerboxtooltip-fabric-5.2.16%2B1.21.11.jar",
          "98cd0950adafa086201d4595e558c15697ba1c9eda1b47c30803081ae48e2594e74cae5b743b3283990fa9d0da6caab87958bf2e97125bc3cb9107f6ab6f1882"));
      addIfMissing(mods, "mousetweaks-", mod(
          "MouseTweaks-fabric-mc1.21.11-2.30.jar",
          "https://cdn.modrinth.com/data/aC3cM3Vq/versions/i1duwnJl/MouseTweaks-fabric-mc1.21.11-2.30.jar",
          "bc2202d067f997a191d6e435d326e12cc5756b72c076e0e342e9f3119dbeb29de7b77fac62d8b48a60e657c79e35bc7e248df969d43f9b5e53492f7890fc2b9c"));
      addIfMissing(mods, "totemcounter-", mod(
          "totemcounter-1.11.2+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/T9R7YTnA/versions/eRAPu7Ge/totemcounter-1.11.2%2Bmc1.21.11.jar",
          "0bc9a07d58e5d2c88a78727802f121fd24da740a4410949cc302e1e19588c48b8a3f3d6105ad3f3b9ca59644a3c42a0e81c1ea8548b84766807bf47da65da11c"));
      addIfMissing(deps, "ukulib-", mod(
          "ukulib-1.10.2+1.21.11.jar",
          "https://cdn.modrinth.com/data/Y8uFrUil/versions/t9ZJ7RPT/ukulib-1.10.2%2B1.21.11.jar",
          "b910faa547c636a73d800d1b9afb66fe92fdfd33caf81a535057db04b814370898b36dce784b2fed8237965cea8c1e2f75871b91bf3c205bfd3382b64878c5a3"));
      addIfMissing(mods, "gamma-utils-", mod(
          "Gamma-Utils-2.5.10+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/wdLuzzEP/versions/aVJkWMQl/Gamma-Utils-2.5.10%2Bmc1.21.11.jar",
          "476bb6ae151ff7136ceea239f2613ba17fff48017f8e58aa2a6ab8920d70733fcbd462560c8cfb3a6e71a752315c5581af8274f09ad79ddc5f964d153609721e"));
      addIfMissing(mods, "custom-crosshair-mod-", mod(
          "custom-crosshair-mod-v1.6.4-fabric-mc1.21.11.jar",
          "https://cdn.modrinth.com/data/o1tyE5vJ/versions/iLIQEttK/custom-crosshair-mod-v1.6.4-fabric-mc1.21.11.jar",
          "6f76393c9b15ff9b5e3ab7cb4e50b2e00506102e0dc40266709b88ca1c045c7283899002175b7f5422472ef65e4e080c834884ac53295c8eea8c0fcfc041d738"));
      addIfMissing(mods, "chat_heads-", mod(
          "chat_heads-1.3.3-fabric-1.21.11.jar",
          "https://cdn.modrinth.com/data/Wb5oqrBJ/versions/ZnrVIaYy/chat_heads-1.3.3-fabric-1.21.11.jar",
          "0bab93319a3fae20199642f29028c6dfbe14c60b478a92fb2c799693e006eff45c9529bdca385e295569943b16332137f26edf2653bb900c17f605d82bfaa31a"));
      addIfMissing(deps, "cloth-config-", mod(
          "cloth-config-21.11.169-fabric.jar",
          "https://cdn.modrinth.com/data/9s6osm5g/versions/H5PKdRcX/cloth-config-21.11.169-fabric.jar",
          "c3be6c1c8a94c69a888b5694e88dfece1e4512944bc32b7ca03f9ff0dbff056c52794598348b661064e68443e973647db76536431c11322a9d66875105ae4d0d"));
      addIfMissing(mods, "status-effect-bars-", mod(
          "status-effect-bars-1.0.10.jar",
          "https://cdn.modrinth.com/data/x02cBj9Y/versions/iY0FQLmu/status-effect-bars-1.0.10.jar",
          "dfa0de9ee020c76a0a648b09b848f52afda711d729e79eec495af8526692989b77cb3acd4fd38acb51452b7963dd5a9c2ff1534f23b26fb878c94309f77e7bbc"));
      addIfMissing(mods, "nochatreports-", mod(
          "NoChatReports-FABRIC-MC1.21.11-v2.18.3.jar",
          "https://cdn.modrinth.com/data/qQyHxfxd/versions/itJ3L9xA/NoChatReports-FABRIC-MC1.21.11-v2.18.3.jar",
          "369f413f19c251f795c1499276909dbfa157662d7fb5e7e99370330849afa16ccba04cc5021d3a76fe50a297a36b4a9597ad572e39d174122644dd8e65e9fece"));

      // NORMAL (OpenGL) renderer stack: Sodium 0.8.15 + Sodium Extra + Reese's + ImmediatelyFast + MoreCulling + Exordium
      replaceOrAdd(normal, "sodium-fabric-", mod(
          "sodium-fabric-0.8.15+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/AANobbMI/versions/YDluZZCl/sodium-fabric-0.8.15%2Bmc1.21.11.jar",
          "3b1b7f8616e65abeff433f7f104b58aa23ae8dc600452bbf44fc31fa384732a5d006df332dfb9784cf2a2eac220fc48ebc7547c023ad564f404a034b4b20fdb5"));
      addIfMissing(normal, "exordium-", mod(
          "exordium-fabric-2.1.1-mc1.21.11.jar",
          "https://cdn.modrinth.com/data/DynYZEae/versions/pZAsvm42/exordium-fabric-2.1.1-mc1.21.11.jar",
          "0e2ba6423aebd245aa5da53449a427b30d89ecfc17a3ec9908ac8df41a700be1d74be91aa5657c1137da6149a00df551161606f867f6c5256f5a31ba2bdd8000"));
      addIfMissing(normal, "sodium-extra-", mod(
          "sodium-extra-fabric-0.9.6+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/PtjYWJkn/versions/FHJKuXxl/sodium-extra-fabric-0.9.6%2Bmc1.21.11.jar",
          "71ab2ff88c5dfcd1908cdda802f4e84c9e5c82187a14c3fc3f8a9841eea80053a68e4e10d142144780198c3c0cfce8872bd64de295ad3d5dde08e068661b6ae3"));
      addIfMissing(normal, "reeses-sodium-options-", mod(
          "reeses-sodium-options-fabric-2.2.9+mc1.21.11.jar",
          "https://cdn.modrinth.com/data/Bh37bMuy/versions/plO4qIIS/reeses-sodium-options-fabric-2.2.9%2Bmc1.21.11.jar",
          "b69b806e9936857ec4f032edfdfa35c6f6d38c631aa89dc29571eab370af723c0cea2f591d9906b832325613e5950db16b0b6ec9ffec4767743dd7236b270c12"));
      addIfMissing(normal, "immediatelyfast-", mod(
          "ImmediatelyFast-Fabric-1.14.4+1.21.11.jar",
          "https://cdn.modrinth.com/data/5ZwdcRci/versions/H6kGSQ5g/ImmediatelyFast-Fabric-1.14.4%2B1.21.11.jar",
          "d8e22ec825a94e10aed6d2b3da258eed2517b86f67c8ef1f5a8cb014ca96227c6d52223c33e39dafefc0ecd3223d87fd13348a9ea8286c1271d3de952586cf27"));
      addIfMissing(normal, "moreculling-", mod(
          "moreculling-fabric-1.21.11-1.6.2.jar",
          "https://cdn.modrinth.com/data/51shyZVL/versions/wOzykoLV/moreculling-fabric-1.21.11-1.6.2.jar",
          "58cec88e84835c543d8604411f89a0984abe51f0332860354355ede290d2442fc33a86ecda1766e0b1a82ba4edfab27f3c9f6855c0af3234e200218b892756f2"));
      // Xaero's World Map & Minimap use RenderType custom-uniform mixins incompatible with 1.21.11 VulkanMod's RenderTypeM,
      // so on 1.21.11 they run in the NORMAL (Sodium) renderer (on 26.4 they work on BOTH Normal and Native Vulkan).
      addIfMissing(normal, "xaeroworldmap-", mod(
          "xaeroworldmap-fabric-1.21.11-1.47.2.jar",
          "https://cdn.modrinth.com/data/NcUtCpym/versions/ksfmc45B/xaeroworldmap-fabric-1.21.11-1.47.2.jar",
          "85fba137b461bd6b68dee71468072082d081d8f8ed2ff2edd13bd57dc3d19bbce5ed77856b360a40384e4a6607fbad48c7c232e179a2504491c215817078aad1"));
      addIfMissing(normal, "xaerominimap-", mod(
          "xaerominimap-fabric-1.21.11-26.6.2.jar",
          "https://cdn.modrinth.com/data/1bokaNcj/versions/g0LRDWwe/xaerominimap-fabric-1.21.11-26.6.2.jar",
          "dd6cb67230b0790f22c4eb7c4bd383a3fe7047e5d0cb0c3acf53b263eaef25c6410ede7b6b5789f2a77d7b6cd294f08d7301f3ceea48d85d2328594de02438fd"));

      // VULKAN renderer stack: Luka's patched VulkanMod 0.6.8+1.21.11-luka.3
      addIfMissing(vulkan, "vulkanmod-", mod(
          "VulkanMod-0.6.8+1.21.11-luka.3.jar",
          "https://client.luka.wtf/mods/1.21.11/VulkanMod-0.6.8+1.21.11-luka.3.jar",
          "eeb30b66419131c90c90c971e1010b7e4f53097bb55c76811a08074c237b2fc0e1f9b30ccc1123eb8faf7a9d4809717b3e32e5d871cb61cd46d5d32d339c8949"));
    } else if (v == GameVersion.V26_4) {
      // Renderer-agnostic release performance mods for Minecraft 26.4 (safe on both OpenGL/Sodium and Native Vulkan)
      addIfMissing(deps, "fabric-api-", mod(
          "fabric-api-0.169.4+26.4.jar",
          "https://cdn.modrinth.com/data/P7dR8mSH/versions/7GNp109z/fabric-api-0.169.4%2B26.4.jar",
          "2fedf0a73f9cee4470fd84c3e6b39413f0a04d84d7a490ea47670747fb026d42d58fae04dd45113ce86e4f6f22fa52bf850d999af68e4260d3df8bde6ddc7dbb"));
      addIfMissing(mods, "lithium-fabric-", mod(
          "lithium-fabric-0.27.0+mc26.4.jar",
          "https://cdn.modrinth.com/data/gvQqBUqZ/versions/TeGISspc/lithium-fabric-0.27.0%2Bmc26.4.jar",
          "1d0913abd81d71841010208f813e9c641a3072ee85a28f2fedc10138ac83d4a395270b624f7157431d31f73bfe2207c367ac82aa436963a62c0e69ed40ede0d6"));
      addIfMissing(mods, "ferritecore-", mod(
          "ferritecore-9.0.0-fabric.jar",
          "https://cdn.modrinth.com/data/uXXizFIs/versions/d5ddUdiB/ferritecore-9.0.0-fabric.jar",
          "d81fa97e11784c19d42f89c2f433831d007603dd7193cee45fa177e4a6a9c52b384b198586e04a0f7f63cd996fed713322578bde9a8db57e1188854ae5cbe584"));
      addIfMissing(mods, "entityculling-", mod(
          "entityculling-fabric-1.12.3-mc26.4.jar",
          "https://cdn.modrinth.com/data/NNAgCjsB/versions/kPeEL9g4/entityculling-fabric-1.12.3-mc26.4.jar",
          "5daf2bded02d9c6648bea87febe9d2d5a870b66c36057543126bfb16efe10201ade14fd86a0627c4216f080c2f1cee405217205595d0cba51ef593e5de39d44f"));
      addIfMissing(mods, "krypton-", mod(
          "krypton-0.3.3.jar",
          "https://cdn.modrinth.com/data/fQEb0iXm/versions/2nI9XGAq/krypton-0.3.3.jar",
          "bc716c934419c7aef55d5d421332cfa7714f371d56ccbf99924f7448e2c2948d43c959e2eb4fb76d4f1adea3e6838e46090f2ef0d5e32af7fddce16b8359c45f"));
      addIfMissing(mods, "badoptimizations-", mod(
          "BadOptimizations-3.0.2-26.1-4.jar",
          "https://cdn.modrinth.com/data/g96Z4WVZ/versions/Yvs8Kmgr/BadOptimizations-3.0.2-26.1-4.jar",
          "717e0f5c2ff2cad37a796c08e3907e47ffb0ee936570bab5999a8b24e12c44323d00281c6070c0f363ebcdebd71627549fe80cf148e803669c78626409a30dc0"));
      addIfMissing(mods, "noisiumed-", mod(
          "noisiumed-fabric-3.1.0+mc26.4.jar",
          "https://cdn.modrinth.com/data/M8MasaZG/versions/WDGBPKrp/noisiumed-fabric-3.1.0%2Bmc26.4.jar",
          "bffc8eedb722038742d55c54b15b58b54723953d9cf873a6977fc49fb5ef29aa83905e9f1f999d6932d49b6fa56e6916ff06f6c0591e98eab51856becb047ff9"));

      // PvP, QoL & Survival mods for 26.4 (work alongside luka-26.4 Right-Shift menu on both OpenGL and Native Vulkan)
      addIfMissing(mods, "xaeroworldmap-", mod(
          "xaeroworldmap-fabric-26.4-1.47.5.jar",
          "https://cdn.modrinth.com/data/NcUtCpym/versions/b2k8JmOb/xaeroworldmap-fabric-26.4-1.47.5.jar",
          "b1962ad227bedc3249bd0cf536f5b22f020a80eb8af15a7e2ed81a98842484723d93a78aab115a9d3933a01e683bcf7896e30f8a4e9b0a898228e08b2de32378"));
      addIfMissing(mods, "xaerominimap-", mod(
          "xaerominimap-fabric-26.4-26.6.4.jar",
          "https://cdn.modrinth.com/data/1bokaNcj/versions/RtnsXSIr/xaerominimap-fabric-26.4-26.6.4.jar",
          "b1e70dd1cc21a1e23e593f7ba32eb6ee11c596b8b501f9341fad7c774c0e1590f51c429c599fb7c9cc3b051a88552a40e2a86cf81fac3eb7a8d8c6832cceaa65"));
      removeByPrefix(mods, "jade-");
      addIfMissing(mods, "shulkerboxtooltip-", mod(
          "shulkerboxtooltip-fabric-5.4.4+26.4.jar",
          "https://cdn.modrinth.com/data/2M01OLQq/versions/KdyofmCJ/shulkerboxtooltip-fabric-5.4.4%2B26.4.jar",
          "f7000e279b6dbf216693f5438079b257802ba7cc034c9951ea4021f1b8e3d6995507b186616ed9ca7d556c6b567ec308957ca49c61106efc4cd2235f9f742c5e"));
      addIfMissing(mods, "mousetweaks-", mod(
          "MouseTweaks-fabric-mc26.4-2.32.jar",
          "https://cdn.modrinth.com/data/aC3cM3Vq/versions/pzdze2tj/MouseTweaks-fabric-mc26.4-2.32.jar",
          "477d3fe9589d2fee884d52fb074ec4371792f96fbf0441a044afe1dbfe1379f8504f48bcd85bc5add62042819b5a7fe63c8a7b86ab786abdadbdee6b13dac3d9"));
      addIfMissing(mods, "gamma-utils-", mod(
          "Gamma-Utils-Fabric-3.2.3+mc26.4.jar",
          "https://cdn.modrinth.com/data/wdLuzzEP/versions/23ioFWTR/Gamma-Utils-Fabric-3.2.3%2Bmc26.4.jar",
          "7be011d7dc04f1851f486027b76d3d9468179d553bcd00ad36c5cfb3b63a0fd60f6f02b16144b42ea5e4beadfa51e540d3e8dfea7f830b6a023ebb6016cc6c02"));
      addIfMissing(deps, "cloth-config-", mod(
          "cloth-config-fabric-26.4.173.jar",
          "https://cdn.modrinth.com/data/9s6osm5g/versions/FFM7lJli/cloth-config-fabric-26.4.173.jar",
          "8531e02454f7385ed74e94045ec4e67752d229d28e6486c0b4a51b37a2acb61394427fef2613772212f0fbdb8b10d5822fc96d8c7d7ca72cffee3f9f46a6c4a1"));
      addIfMissing(mods, "chat_heads-", mod(
          "chat_heads-1.3.4-fabric-26.4.jar",
          "https://cdn.modrinth.com/data/Wb5oqrBJ/versions/yJAlTDN6/chat_heads-1.3.4-fabric-26.4.jar",
          "27b23217ed6b7c9caec0c46f17235bd2e4d2c14d51f70c60785dc4ab3cb111028822114868dca23b2ec30ff1368399522139a74d76ce4c57e4430b2f0a83b664"));
      addIfMissing(mods, "status-effect-bars-", mod(
          "status-effect-bars-1.0.13.jar",
          "https://cdn.modrinth.com/data/x02cBj9Y/versions/DCkXnx6u/status-effect-bars-1.0.13.jar",
          "7d20680e60869de101e5f6d34b7bd528c13aa18a61187eb793210e68af7e22db65b1e6af73d3d535bd5088f79cf2174146a22e86d91fcb06273f746616b49fe9"));
      addIfMissing(mods, "nochatreports-", mod(
          "NoChatReports-FABRIC-MC26.4-v2.22.0.jar",
          "https://cdn.modrinth.com/data/qQyHxfxd/versions/WLLkkqgS/NoChatReports-FABRIC-MC26.4-v2.22.0.jar",
          "f19cc8a6bad6b508d8880ac385b3f04b60ef166b93757f8caafbe5bb111c29da251f0c760de91399ee9aa6c1106740ddd276410435e47898b8eb8bd833ad42a4"));
      addIfMissing(mods, "appleskin-", mod(
          "appleskin-fabric-mc26.4-3.0.10.jar",
          "https://cdn.modrinth.com/data/EsAfCjCV/versions/isur8gjV/appleskin-fabric-mc26.4-3.0.10.jar",
          "385a0142faf58f37a8c821ce3166a524ec21e6b86fc59cda02a142cab9b7f54206dddc59082f9524329727d56f5374f7b2c96eedd14099e642b525a53cec8212"));
      addIfMissing(mods, "totemcounter-", mod(
          "totemcounter-fabric-1.15.0+mc26.4.jar",
          "https://cdn.modrinth.com/data/T9R7YTnA/versions/euyzCT8P/totemcounter-fabric-1.15.0%2Bmc26.4.jar",
          "2230b167d069ebcb1e31839cf0da6cd0ddd4390376fe9383cb470c5064acf3f9089d6e1bc8765f8544c1a8b3b7c66d3e298f11f4700a4c42339ad29978669e0c"));
      addIfMissing(deps, "ukulib-", mod(
          "ukulib-fabric-2.3.0+26.4.jar",
          "https://cdn.modrinth.com/data/Y8uFrUil/versions/TlU2wfsm/ukulib-fabric-2.3.0%2B26.4.jar",
          "14ed19e4435bad581b0ea9da77a163577ea302c937539235ed1493ff95afea60ff0575411069e0d8bbbd1a4dffd5ea6271d0148197175008ae0dd3f36c3f8ff7"));
      addIfMissing(mods, "neat-", mod(
          "Neat-26.4-51-FABRIC.jar",
          "https://cdn.modrinth.com/data/Ins7SzzR/versions/PUU9fRiM/Neat-26.4-51-FABRIC.jar",
          "f420fb7c1e3c823a18d0f4c97d6ec3d0c331c1a0768866960a46632eba5bb3d4cd16e2545608bd4bac2f1aafbfef489e0c039b11d3f0585cb36cb467040c0691"));
      addIfMissing(mods, "custom-crosshair-mod-", mod(
          "custom-crosshair-mod-v1.6.10-fabric-mc26.4.jar",
          "https://cdn.modrinth.com/data/o1tyE5vJ/versions/TQkRXdB7/custom-crosshair-mod-v1.6.10-fabric-mc26.4.jar",
          "95a6317dae9407686c20c5cef1f66336eb9b8ab74e89d086cb1cb60fd33dbcc8800fc80a74f968735104491fdc9909de5ebc212ca309a0081b0f242c179a6782"));

      // NORMAL (OpenGL) renderer stack: Sodium 0.9.4 + Sodium Extra + Reese's + ImmediatelyFast + MoreCulling
      replaceOrAdd(normal, "sodium-fabric-", mod(
          "sodium-fabric-0.9.4+mc26.4.jar",
          "https://cdn.modrinth.com/data/AANobbMI/versions/Q5eO2uNw/sodium-fabric-0.9.4%2Bmc26.4.jar",
          "e4dea8840af5397584f0b665b6acc551ce0170e41f47428b11f18755269203c7ab3133d89e171ea28af14dfdad279e328252246e7d1d137315e258df6cb3f391"));
      addIfMissing(normal, "moreculling-", mod(
          "moreculling-fabric-26.4-1.10.0-beta.1.jar",
          "https://cdn.modrinth.com/data/51shyZVL/versions/cBIRPdu5/moreculling-fabric-26.4-1.10.0-beta.1.jar",
          "24fb0eb25b3fba3c1115e90e03c2cb324793503854331ae5c4cdc86745191d3d7122d7585c9cbe2fc736d114b1abfc909017754b85208dd7e4416ffad3e6557c"));
      addIfMissing(normal, "sodium-extra-", mod(
          "sodium-extra-fabric-0.9.9+mc26.4.jar",
          "https://cdn.modrinth.com/data/PtjYWJkn/versions/ay38rG5p/sodium-extra-fabric-0.9.9%2Bmc26.4.jar",
          "6afeba4628febd30677dedad78aba5b8cf2752da4b5363107828ab48bc3ad9f2027a1bdd475b9a72cf31c1de29a6129fc317aad8fb0472064832ae0f5bd568df"));
      addIfMissing(normal, "reeses-sodium-options-", mod(
          "reeses-sodium-options-fabric-2.2.9+mc26.4.jar",
          "https://cdn.modrinth.com/data/Bh37bMuy/versions/Yswi3f0r/reeses-sodium-options-fabric-2.2.9%2Bmc26.4.jar",
          "498a89b4135723721b315533414d7bf2518b11466752e95a4889af06212a80ffeda4d2eca2ccd5105221d5592ae2892d300b4d13f8ea1dfdc7bc9569a58294df"));
      addIfMissing(normal, "immediatelyfast-", mod(
          "ImmediatelyFast-Fabric-1.18.0+26.4.jar",
          "https://cdn.modrinth.com/data/5ZwdcRci/versions/VMPIPJjH/ImmediatelyFast-Fabric-1.18.0%2B26.4.jar",
          "b17df2327e6053c9568cbee7bcd0f283b93f9520ebc70b5cfcd1499261ef8253d6216d932b1a288b561b2809c35804688df7f6948dae16f55a733d0b8be9895f"));

      // VULKAN on 26.4 uses Mojang's native RenderPearl Vulkan backend via --graphicsBackend vulkan (no extra jar)
      if (!gameArgs.containsKey("normal")) gameArgs.put("normal", Arrays.<Object>asList("--graphicsBackend", "opengl"));
      if (!gameArgs.containsKey("vulkan")) gameArgs.put("vulkan", Arrays.<Object>asList("--graphicsBackend", "vulkan"));
    }

    renderers.put("normal", normal);
    renderers.put("vulkan", vulkan);
    out.put("mods", mods);
    out.put("dependencies", deps);
    out.put("renderers", renderers);
    if (!gameArgs.isEmpty()) out.put("gameArgs", gameArgs);
    return out;
  }

  /**
   * Writes Apple Silicon M4-tuned default configs for Sodium, ImmediatelyFast, EntityCulling, MoreCulling, and
   * VulkanMod into the version's game/config folder. Never overwrites a config file that already exists.
   */
  static void writeOptimizedConfigs(File home, GameVersion v) throws IOException {
    if (!v.modern) return;
    File config = new File(home, "game/config");
    config.mkdirs();

    // Keep chunk meshing on P-cores (4 threads on M4) and frame queue low-latency (1-2 frames) for silky 165 Hz pacing.
    int pCoreThreads = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));

    writeIfAbsent(new File(config, "sodium-options.json"),
        "{\n"
        + "  \"quality\": {\n"
        + "    \"hidden_fluid_culling\": true,\n"
        + "    \"improved_fluid_shaping\": false,\n"
        + "    \"use_closest_point_entity_sort\": false,\n"
        + "    \"pixel_filtering_mode\": \"NEAREST\"\n"
        + "  },\n"
        + "  \"advanced\": {\n"
        + "    \"enable_memory_tracing\": false,\n"
        + "    \"use_advanced_staging_buffers\": true,\n"
        + "    \"cpu_render_ahead_limit\": 1\n"
        + "  },\n"
        + "  \"performance\": {\n"
        + "    \"chunk_builder_threads\": " + pCoreThreads + ",\n"
        + "    \"chunk_build_defer_mode\": \"ALWAYS\",\n"
        + "    \"animate_only_visible_textures\": true,\n"
        + "    \"use_entity_culling\": true,\n"
        + "    \"use_fog_occlusion\": true,\n"
        + "    \"use_block_face_culling\": true,\n"
        + "    \"use_no_error_g_l_context\": true,\n"
        + "    \"quad_splitting_mode\": \"SAFE\"\n"
        + "  },\n"
        + "  \"notifications\": {\n"
        + "    \"has_cleared_donation_button\": true,\n"
        + "    \"has_seen_donation_prompt\": true\n"
        + "  }\n"
        + "}\n");

    writeIfAbsent(new File(config, "immediatelyfast.json"),
        "{\n"
        + "  \"font_atlas_resizing\": true,\n"
        + "  \"map_atlas_generation\": true,\n"
        + "  \"hud_batching\": true,\n"
        + "  \"fast_text_lookup\": true,\n"
        + "  \"fast_buffer_upload\": true,\n"
        + "  \"experimental_disable_error_checking\": true,\n"
        + "  \"experimental_disable_resource_pack_conflict_handling\": false,\n"
        + "  \"experimental_sign_text_buffering\": true,\n"
        + "  \"experimental_screen_batching\": true\n"
        + "}\n");

    writeIfAbsent(new File(config, "entityculling.json"),
        "{\n"
        + "  \"configVersion\": 7,\n"
        + "  \"renderNametagsThroughWalls\": true,\n"
        + "  \"tracingDistance\": 128,\n"
        + "  \"debugMode\": false,\n"
        + "  \"sleepDelay\": 10,\n"
        + "  \"hitboxLimit\": 50,\n"
        + "  \"skipMarkerArmorStands\": true,\n"
        + "  \"tickCulling\": true,\n"
        + "  \"disableF3\": false,\n"
        + "  \"skipEntityCulling\": false,\n"
        + "  \"skipBlockEntityCulling\": false\n"
        + "}\n");

    // Sodium Extra: PvP-clean visuals & extra FPS (disable heavy rain splash, fog, biome transitions)
    writeIfAbsent(new File(config, "sodium-extra-options.json"),
        "{\n"
        + "  \"animation_settings\": {\n"
        + "    \"animation\": true,\n"
        + "    \"water\": true,\n"
        + "    \"lava\": true,\n"
        + "    \"fire\": true,\n"
        + "    \"portal\": true,\n"
        + "    \"block_animations\": true,\n"
        + "    \"sculk_sensor\": false\n"
        + "  },\n"
        + "  \"particle_settings\": {\n"
        + "    \"particles\": true,\n"
        + "    \"rain_splash\": false,\n"
        + "    \"block_break\": true,\n"
        + "    \"block_breaking\": true\n"
        + "  },\n"
        + "  \"detail_settings\": {\n"
        + "    \"sky\": true,\n"
        + "    \"sun_moon\": true,\n"
        + "    \"stars\": true,\n"
        + "    \"rain_snow\": true,\n"
        + "    \"biome_colors\": true,\n"
        + "    \"sky_colors\": true\n"
        + "  },\n"
        + "  \"render_settings\": {\n"
        + "    \"global_fog\": false,\n"
        + "    \"light_updates\": true,\n"
        + "    \"item_frame\": true,\n"
        + "    \"armor_stand\": true,\n"
        + "    \"painting\": true,\n"
        + "    \"piston\": true,\n"
        + "    \"beacon_beam\": true,\n"
        + "    \"enchanting_table_book\": false\n"
        + "  },\n"
        + "  \"extra_settings\": {\n"
        + "    \"overlay_corner\": \"TOP_LEFT\",\n"
        + "    \"text_contrast\": \"SHADOW\",\n"
        + "    \"show_fps\": false,\n"
        + "    \"show_f_p_s_extended\": false,\n"
        + "    \"show_coords\": false,\n"
        + "    \"reduce_resolution_on_mac\": true,\n"
        + "    \"cloud_height\": 192,\n"
        + "    \"toasts\": false,\n"
        + "    \"advancement_toast\": false,\n"
        + "    \"recipe_toast\": false,\n"
        + "    \"system_toast\": false,\n"
        + "    \"tutorial_toast\": false,\n"
        + "    \"instant_sneak\": false,\n"
        + "    \"prevent_shaders\": false,\n"
        + "    \"use_fast_random\": true\n"
        + "  }\n"
        + "}\n");

    // BadOptimizations: enable every safe client FPS optimization
    writeIfAbsent(new File(config, "badoptimizations.txt"),
        "config_version: 4\n"
        + "enable_lightmap_caching: true\n"
        + "lightmap_time_change_needed_for_update: 80\n"
        + "enable_sky_color_caching: true\n"
        + "enable_remove_redundant_fov_calculations: true\n"
        + "enable_debug_renderer_disable_if_not_needed: true\n"
        + "enable_particle_manager_optimization: true\n"
        + "enable_toast_optimizations: true\n"
        + "enable_sky_angle_caching_in_worldrenderer: true\n"
        + "enable_block_entity_renderer_caching: true\n"
        + "enable_entity_renderer_caching: true\n"
        + "enable_entity_flag_caching: true\n"
        + "enable_remove_tutorial_if_not_demo: true\n"
        + "show_f3_text: false\n");

    // Xaero's Minimap & World Map: disable heavy underground cave-scanning for maximum PvP FPS
    writeIfAbsent(new File(config, "xaerominimap.txt"),
        "ignoreUpdate:0\n"
        + "minimap:true\n"
        + "caveMaps:0\n"
        + "minimapSize:140\n"
        + "chunkGrid:-1\n"
        + "slimeChunks:false\n"
        + "displayWaypoints:true\n"
        + "deathpoints:true\n"
        + "oldDeathpoints:true\n"
        + "showCoords:false\n"
        + "lockNorth:false\n"
        + "antiAliasing:false\n"
        + "displayRedstone:false\n"
        + "manualCaveModeStart:-1\n"
        + "terrainSlopes:2\n"
        + "biomeColorsVanillaMode:false\n");

    writeIfAbsent(new File(config, "xaeroworldmap.txt"),
        "ignoreUpdate:0\n"
        + "caveModeAllowed:false\n"
        + "chunkGrid:false\n"
        + "terrainSlopes:2\n"
        + "biomeColorsVanillaMode:false\n"
        + "loadChunks:true\n"
        + "updateChunks:true\n"
        + "antiAliasing:false\n");

    if (v == GameVersion.V1_21_11) {
      // Cap C2ME worker threads on M4 so background chunk work stays off the main render core
      writeIfAbsent(new File(config, "c2me.toml"),
          "version = 3\n"
          + "[generalOptimizations]\n"
          + "  optimizeAsyncChunkLoading = true\n"
          + "[ioSystem]\n"
          + "  async = true\n"
          + "[threadedWorldGen]\n"
          + "  enabled = true\n"
          + "  allowThreadedFeatures = true\n"
          + "  reduceLockRadius = true\n"
          + "[vanillaWorldGenOptimizations]\n"
          + "  enabled = true\n"
          + "  useEndBiomeCache = true\n"
          + "defaultGlobalExecutorParallelism = " + pCoreThreads + "\n");
      writeIfAbsent(new File(config, "moreculling.toml"),
          "enableSodiumMenu = true\n"
          + "blockStateCulling = true\n"
          + "customBlockStateCulling = true\n"
          + "itemFrameMapCulling = true\n"
          + "leavesCullingMode = \"DEPTH\"\n"
          + "leavesCullingAmount = 2\n"
          + "includeMangroveRoots = true\n"
          + "endGatewayCulling = true\n"
          + "beaconBeamCulling = true\n"
          + "cloudCulling = true\n"
          + "signTextCulling = true\n"
          + "rainCulling = true\n");

      // VulkanMod config matching net.vulkanmod.config.Config fields (3-frame pipeline + aggressive culling + no animated textures for max FPS)
      writeIfAbsent(new File(config, "vulkanmod_settings.json"),
          "{\n"
          + "  \"windowMode\": 0,\n"
          + "  \"advCulling\": 3,\n"
          + "  \"indirectDraw\": true,\n"
          + "  \"uniqueOpaqueLayer\": true,\n"
          + "  \"entityCulling\": true,\n"
          + "  \"device\": -1,\n"
          + "  \"ambientOcclusion\": 0,\n"
          + "  \"frameQueueSize\": 2,\n"
          + "  \"builderThreads\": " + pCoreThreads + ",\n"
          + "  \"backFaceCulling\": true,\n"
          + "  \"textureAnimations\": false\n"
          + "}\n");
      writeIfAbsent(new File(config, "exordium.json"),
          "{\n"
          + "  \"enabled\": true,\n"
          + "  \"fps\": 30\n"
          + "}\n");
    }
  }

  private static void writeIfAbsent(File file, String content) throws IOException {
    if (file.exists()) return;
    file.getParentFile().mkdirs();
    File part = new File(file.getPath() + ".part");
    Files.write(part.toPath(), content.getBytes(StandardCharsets.UTF_8));
    Files.move(part.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  }

  private static Map<String, Object> mod(String file, String url, String sha512) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("file", file);
    m.put("url", url);
    m.put("sha512", sha512);
    return m;
  }

  private static void removeByPrefix(List<Object> list, String prefixLower) {
    list.removeIf(o -> matchesPrefix(o, prefixLower));
  }

  private static void addIfMissing(List<Object> list, String prefixLower, Map<String, Object> entry) {
    for (Object o : list) {
      if (matchesPrefix(o, prefixLower)) return;
    }
    list.add(entry);
  }

  private static void replaceOrAdd(List<Object> list, String prefixLower, Map<String, Object> entry) {
    for (int i = 0; i < list.size(); i++) {
      if (matchesPrefix(list.get(i), prefixLower)) {
        list.set(i, entry);
        return;
      }
    }
    list.add(entry);
  }

  @SuppressWarnings("unchecked")
  private static boolean matchesPrefix(Object o, String prefixLower) {
    if (!(o instanceof Map)) return false;
    Object f = ((Map<String, Object>) o).get("file");
    return f instanceof String && ((String) f).toLowerCase(Locale.ROOT).startsWith(prefixLower);
  }

  @SuppressWarnings("unchecked")
  private static List<Object> copyList(Object o) {
    return o instanceof List ? new ArrayList<>((List<Object>) o) : new ArrayList<>();
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> copyMap(Object o) {
    return o instanceof Map ? new LinkedHashMap<>((Map<String, Object>) o) : new LinkedHashMap<>();
  }

  private static String str(Object o) {
    return o instanceof String ? (String) o : "";
  }
}
