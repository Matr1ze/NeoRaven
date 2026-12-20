package xyz.daikirai.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import xyz.daikirai.gui.InfoHudEditor;
import xyz.daikirai.gui.onyx.hud.KeybindsHidden;
import xyz.daikirai.lua.LuaTextSetting;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.ProfileManagerModule;
import xyz.daikirai.module.ScriptManagerModule;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.combat.KillAura2Module;
import xyz.daikirai.module.movement.SprintModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.JumpCirclesModule;
import xyz.daikirai.module.render.RainReflectionsModule;
import xyz.daikirai.module.render.VictoryEffectModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.render.WeaponWispsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public class Profile {
   public String name;
   public String path;

   public Profile(String name, String path) {
      this.set(name, path);
   }

   public void set(String name, String path) {
      this.name = name;
      this.path = path;
   }

   public boolean load() {
      File file = new File(this.path);
      if (file.exists() && file.isFile() && file.canRead()) {
         Profiles.current = null;
         Profiles.modified = false;
         Sounds.suppress(true);
         ChatCommands.panic();

         try {
            JsonObject root = new JsonParser().parse(readText(file)).getAsJsonObject();
            JsonArray arr = root.getAsJsonArray("modules");
            migrateCustomGui(arr);
            migrateHudViewSettings(arr);
            ModuleManager.gui.migrateProfile(arr);
            JsonElement hiddenKeybinds = root.get("hiddenKeybinds");
            KeybindsHidden.useProfile(hiddenKeybinds);
            ClickGuiModule.liquidGlass.set(false);
            ClickGuiModule.translucentHudBlur.set(false);
            ClickGuiModule.softHudBlur.set(false);
            ClickGuiModule.hudBlurBloom.set(false);
            ClickGuiModule.hudBlurStrength.setValue(ClickGuiModule.hudBlurStrength.defaultValue);
            ClickGuiModule.hudBloomStrength.setValue(ClickGuiModule.hudBloomStrength.defaultValue);
            ClickGuiModule.hudShadowStrength.setValue(ClickGuiModule.hudShadowStrength.defaultValue);
            ClickGuiModule.hudBlurOpacity.setValue(ClickGuiModule.hudBlurOpacity.defaultValue);
            ScaffoldModule.resetBlockHudSettings();
            if (Scaffold2Module.instance != null) {
               Scaffold2Module.instance.resetBlockHudSettings();
            }

            ArrayListModule.instance.resetProfileMode();
            CustomGuiModule.resetProfileMode();
            VictoryEffectModule victoryEffect = (VictoryEffectModule)ModuleManager.get("Victory Effect");
            if (victoryEffect != null) {
               victoryEffect.resetProfileSettings();
            }

            RainReflectionsModule rain = (RainReflectionsModule)ModuleManager.get("Rain Reflections");
            if (rain != null) {
               rain.resetProfileSettings();
            }

            for (JsonElement e : arr) {
               JsonObject o = e.getAsJsonObject();
               String name = string(o, "name");

               for (Module m : new ArrayList<>(ModuleManager.modules)) {
                  if (m.saveName().equals(name)) {
                     Boolean enabled = bool(o, "enabled");
                     m.releaseBind();
                     m.setBind(integer(o, "keybind"));
                     m.setHoldBind(Boolean.TRUE.equals(bool(o, "holdBind")));
                     Boolean hidden = bool(o, "hidden");
                     if (hidden != null) {
                        m.hidden = hidden;
                     }

                     if (m == ModuleManager.hud) {
                        Integer x = integerOrNull(o, "posX");
                        Integer y = integerOrNull(o, "posY");
                        if (x != null) {
                           HudModule.posX = x;
                        }

                        if (y != null) {
                           HudModule.posY = y;
                        }
                     } else if (m == ModuleManager.settings) {
                        Integer x = integerOrNull(o, "posX");
                        Integer y = integerOrNull(o, "posY");
                        if (x != null) {
                           InfoHudEditor.hudX = x;
                        }

                        if (y != null) {
                           InfoHudEditor.hudY = y;
                        }
                     } else if (m == ModuleManager.get("Sprint")) {
                        Integer x = integerOrNull(o, "posX");
                        Integer y = integerOrNull(o, "posY");
                        if (x != null) {
                           SprintModule.posX = x;
                        }

                        if (y != null) {
                           SprintModule.posY = y;
                        }

                        String text = string(o, "text");
                        if (!text.isEmpty()) {
                           SprintModule.setText(text);
                        }
                     } else if (m == ModuleManager.get("Name Hider")) {
                        String cname = string(o, "cname");
                        if (!cname.isEmpty()) {
                           ChatCommands.nameHiderRaw = cname;
                           ChatCommands.nameHider = Chat.color(cname);
                        }
                     }

                     for (Setting s : m.persistedSettings()) {
                        String key = settingKey(m, s);
                        if (!o.has(key) && m instanceof KillAura2Module && m.getSettings().contains(s)) {
                           key = s.getName();
                        }

                        if (s instanceof LuaTextSetting) {
                           if (o.has(key)) {
                              ((LuaTextSetting)s).setValue(string(o, key));
                           }
                        } else if (s instanceof ColorSetting) {
                           loadColor(o.get(key), (ColorSetting)s);
                        } else if (!(m instanceof JumpCirclesModule) || !(s instanceof ButtonSetting) || !((ButtonSetting)s).isMethodButton()) {
                           if (s instanceof SliderSetting) {
                              Double d = number(o, key);
                              if ("TargetStrafe".equals(name) && "Range".equals(key) && o.has("Radius")) {
                                 Double oldRadius = number(o, "Radius");
                                 if (oldRadius != null) {
                                    d = Math.max(0.2, Math.min(6.0, oldRadius));
                                 }
                              }

                              if (d == null && m instanceof WeaponWispsModule && ("Held radius".equals(s.getName()) || "Attack radius".equals(s.getName()))) {
                                 d = number(o, "Radius");
                              }

                              if (d != null) {
                                 SliderSetting slider = (SliderSetting)s;
                                 if (!slider.isMode()) {
                                    slider.setValueRaw(d);
                                 } else {
                                    slider.setValue(d);
                                 }
                              }
                           } else if (s instanceof ButtonSetting) {
                              Boolean b = bool(o, key);
                              if (b != null) {
                                 ButtonSetting button = (ButtonSetting)s;
                                 button.set(b);
                                 m.guiButtonToggled(button);
                              }
                           }
                        }
                     }

                     if (m instanceof JumpCirclesModule) {
                        JumpCirclesModule circles = (JumpCirclesModule)m;
                        Integer color = integerOrNull(o, "circleColor");
                        if (!o.has("Color") && color != null) {
                           circles.colorSetting().setColor(color);
                        }

                        circles.setText(o.has("circleText") ? string(o, "circleText") : circles.text());
                     }

                     if (m instanceof WatermarkModule) {
                        String island = string(o, "islandText");
                        if (!island.isEmpty()) {
                           ((WatermarkModule)m).setIslandText(island);
                        }
                     }

                     m.guiUpdate();
                     if (m.persistsEnabledState()
                        && Boolean.TRUE.equals(enabled)
                        && !m.isEnabled()
                        && !SettingsModule.disableModulesOnLoad.isToggled()
                        && m != ModuleManager.commandLine
                        && m != ModuleManager.gui
                        && !m.isHoldBind()) {
                        m.enable();
                     }
                     break;
                  }
               }
            }

            ModuleManager.gui.guiButtonToggled(ClickGuiModule.liquidGlass);
            WatermarkModule.island().refreshIdleLabel();
            if (hiddenKeybinds == null && KeybindsHidden.size() > 0) {
               try {
                  writeHiddenKeybinds(file, KeybindsHidden.toJson(), false);
               } catch (IOException e) {
                  System.err.println("[onyx] could not migrate hidden keybinds into " + this.name + ": " + e);
               }
            }

            Profiles.current = this;
            return true;
         } catch (Exception e) {
            KeybindsHidden.useProfile(null);
            return false;
         } finally {
            Sounds.suppress(false);
         }
      } else {
         return false;
      }
   }

   public int keybind() {
      int n = 0;
      File file = new File(this.path);
      if (file.exists() && file.isFile() && file.canRead()) {
         try {
            n = integer(new JsonParser().parse(readText(file)).getAsJsonObject(), "keybind");
         } catch (Exception var4) {
         }
      }

      return n;
   }

   public boolean save() {
      try {
         File file = new File(this.path);
         if (!file.exists() || !file.isFile()) {
            file.createNewFile();
         }

         JsonWriter w = new JsonWriter(new OutputStreamWriter(new FileOutputStream(file), "UTF-8"));
         Throwable var3 = null;

         try {
            w.setIndent("    ");
            w.beginObject();
            Module self = Profiles.profiles.get(this);
            w.name("keybind").value(self == null ? 0L : self.getKeycode());
            w.name("hiddenKeybinds").beginArray();

            for (JsonElement keybind : KeybindsHidden.toJson()) {
               w.value(keybind.getAsString());
            }

            w.endArray();
            w.name("modules");
            w.beginArray();

            for (Module m : ModuleManager.modules) {
               if (!m.isProfile() && !(m instanceof ProfileManagerModule) && !(m instanceof ScriptManagerModule)) {
                  w.beginObject();
                  w.name("name").value(m.saveName());
                  w.name("enabled").value(m.persistsEnabledState() && m.isEnabled());
                  w.name("hidden").value(m.isHidden());
                  w.name("keybind").value(m.getKeycode());
                  w.name("holdBind").value(m.isHoldBind());
                  if (m == ModuleManager.hud) {
                     w.name("posX").value(HudModule.posX);
                     w.name("posY").value(HudModule.posY);
                  } else if (m == ModuleManager.settings) {
                     w.name("posX").value(InfoHudEditor.hudX);
                     w.name("posY").value(InfoHudEditor.hudY);
                  } else if (m == ModuleManager.get("Sprint")) {
                     w.name("posX").value(SprintModule.posX);
                     w.name("posY").value(SprintModule.posY);
                     w.name("text").value(SprintModule.storedText());
                  } else if (m == ModuleManager.get("Name Hider")) {
                     w.name("cname").value(ChatCommands.nameHiderRaw);
                  }

                  for (Setting s : m.persistedSettings()) {
                     if (s.saved) {
                        String key = settingKey(m, s);
                        if (s instanceof LuaTextSetting) {
                           w.name(key).value(((LuaTextSetting)s).value());
                        } else if (s instanceof ColorSetting) {
                           ColorSetting color = (ColorSetting)s;
                           w.name(key).beginObject();
                           w.name("value").value(color.customColor());
                           w.name("accent").value(color.followsTheme());
                           w.endObject();
                        } else if (s instanceof SliderSetting) {
                           w.name(key).value(((SliderSetting)s).getInput());
                        } else if (s instanceof ButtonSetting) {
                           w.name(key).value(((ButtonSetting)s).isToggled());
                        }
                     }
                  }

                  if (m instanceof JumpCirclesModule) {
                     JumpCirclesModule circles = (JumpCirclesModule)m;
                     w.name("circleText").value(circles.text());
                  }

                  if (m instanceof WatermarkModule) {
                     w.name("islandText").value(((WatermarkModule)m).islandText());
                  }

                  w.endObject();
               }
            }

            w.endArray();
            w.endObject().flush();
         } catch (Throwable var19) {
            var3 = var19;
            throw var19;
         } finally {
            if (w != null) {
               if (var3 != null) {
                  try {
                     w.close();
                  } catch (Throwable var18) {
                     var3.addSuppressed(var18);
                  }
               } else {
                  w.close();
               }
            }
         }

         Profiles.current = this;
         Profiles.modified = false;
         return true;
      } catch (Exception e) {
         return false;
      }
   }

   public static void writeHiddenKeybinds(File file, JsonArray entries, boolean allowNew) throws IOException {
      JsonObject root;
      if (!file.exists() && allowNew) {
         root = new JsonObject();
      } else {
         try {
            root = new JsonParser().parse(readText(file)).getAsJsonObject();
         } catch (RuntimeException e) {
            throw new IOException("Could not read config: " + file.getName(), e);
         }
      }

      root.add("hiddenKeybinds", entries);
      Path target = file.toPath().toAbsolutePath();
      Path dir = target.getParent();
      if (allowNew) {
         Files.createDirectories(dir);
      }

      Path tmp = Files.createTempFile(dir, "neoraven-profile-", ".tmp");

      try {
         JsonWriter writer = new JsonWriter(Files.newBufferedWriter(tmp, StandardCharsets.UTF_8));
         Throwable var8 = null;

         try {
            writer.setIndent("    ");
            new GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(root, writer);
         } catch (Throwable var29) {
            var8 = var29;
            throw var29;
         } finally {
            if (writer != null) {
               if (var8 != null) {
                  try {
                     writer.close();
                  } catch (Throwable var27) {
                     var8.addSuppressed(var27);
                  }
               } else {
                  writer.close();
               }
            }
         }

         try {
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(tmp);
      }
   }

   private static String readText(File file) throws IOException {
      byte[] data = Files.readAllBytes(file.toPath());

      try {
         CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();
         decoder.onMalformedInput(CodingErrorAction.REPORT);
         return decoder.decode(ByteBuffer.wrap(data)).toString();
      } catch (CharacterCodingException legacyEncoding) {
         return new String(data);
      }
   }

   private static String settingKey(Module module, Setting setting) {
      if (module == ModuleManager.gui) {
         return ModuleManager.gui.profileSettingKey(setting);
      } else if (module instanceof ArrayListModule) {
         return ((ArrayListModule)module).profileSettingKey(setting);
      } else {
         return module instanceof KillAura2Module ? ((KillAura2Module)module).profileSettingKey(setting) : setting.getName();
      }
   }

   private static void migrateHudViewSettings(JsonArray modules) {
      JsonObject oldHud = null;
      JsonObject clickGui = null;
      String[] keys = new String[]{"View motion", "Motion amount", "3D HUD", "3D tilt"};

      for (JsonElement element : modules) {
         JsonObject module = element.getAsJsonObject();
         String name = string(module, "name");
         if (name.equals("HUD")) {
            oldHud = module;
         } else if (name.equals("Click GUI")) {
            clickGui = module;
         }
      }

      if (oldHud != null) {
         boolean hasLegacySetting = false;

         for (String key : keys) {
            hasLegacySetting |= oldHud.has(key);
         }

         if (hasLegacySetting) {
            if (clickGui == null) {
               clickGui = new JsonObject();
               clickGui.addProperty("name", "Click GUI");
               modules.add(clickGui);
            }

            for (String key : keys) {
               if (oldHud.has(key) && !clickGui.has(key)) {
                  clickGui.add(key, oldHud.get(key));
               }

               oldHud.remove(key);
            }
         }
      }
   }

   private static void migrateCustomGui(JsonArray modules) {
      JsonObject scoreboard = null;
      JsonObject tablist = null;
      JsonObject watermark = null;
      boolean hasCustomGui = false;

      for (JsonElement element : modules) {
         JsonObject module = element.getAsJsonObject();
         String name = string(module, "name");
         if (name.equals("CustomGui")) {
            hasCustomGui = true;
         } else if (name.equals("Scoreboard")) {
            scoreboard = module;
         } else if (name.equals("Tablist")) {
            tablist = module;
         } else if (name.equals("Watermark")) {
            watermark = module;
         }
      }

      if (tablist != null) {
         boolean tablistEnabled = Boolean.TRUE.equals(bool(tablist, "enabled"));
         if (watermark == null) {
            watermark = new JsonObject();
            watermark.addProperty("name", "Watermark");
            modules.add(watermark);
         }

         watermark.addProperty("Tablist", tablistEnabled);
         if (tablistEnabled) {
            watermark.addProperty("enabled", true);
         }

         copyCustomGuiSettings(watermark, tablist, "Tablist", "Scale", "Frosted glass", "Server text", "Show ping");
      }

      if (!hasCustomGui && scoreboard != null) {
         boolean scoreboardEnabled = Boolean.TRUE.equals(bool(scoreboard, "enabled"));
         JsonObject customGui = new JsonObject();
         customGui.addProperty("name", "CustomGui");
         customGui.addProperty("enabled", scoreboardEnabled);
         customGui.addProperty("Scoreboard", scoreboardEnabled);
         copyCustomGuiSettings(customGui, scoreboard, "Scoreboard", "Scale", "Position X", "Position Y", "Frosted glass", "Show scores");
         modules.add(customGui);
      }
   }

   private static void copyCustomGuiSettings(JsonObject target, JsonObject source, String prefix, String... names) {
      if (source != null) {
         for (String name : names) {
            if (source.has(name)) {
               target.add(prefix + ": " + name, source.get(name));
            }
         }
      }
   }

   private static void loadColor(JsonElement element, ColorSetting color) {
      if (element != null && !element.isJsonNull()) {
         try {
            if (element.isJsonObject()) {
               JsonObject value = element.getAsJsonObject();
               Integer custom = integerOrNull(value, "value");
               Boolean accent = bool(value, "accent");
               color.setAppearance(custom == null ? color.customColor() : custom, accent == null ? color.followsTheme() : accent);
            } else if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
               color.setColor(element.getAsInt());
            }
         } catch (RuntimeException var5) {
         }
      }
   }

   private static String string(JsonObject o, String k) {
      try {
         return o.get(k).getAsString();
      } catch (Exception e) {
         return "";
      }
   }

   private static Boolean bool(JsonObject o, String k) {
      try {
         return o.get(k).getAsBoolean();
      } catch (Exception e) {
         return null;
      }
   }

   private static int integer(JsonObject o, String k) {
      try {
         return o.get(k).getAsInt();
      } catch (Exception e) {
         return 0;
      }
   }

   private static Integer integerOrNull(JsonObject o, String k) {
      try {
         return o.get(k).getAsInt();
      } catch (Exception e) {
         return null;
      }
   }

   private static Double number(JsonObject o, String k) {
      try {
         return o.get(k).getAsDouble();
      } catch (Exception e) {
         return null;
      }
   }
}
