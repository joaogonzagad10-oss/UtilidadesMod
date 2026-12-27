package com.zonolox.luvadocolapso.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class Teclas {
    public static final KeyMapping RODA = new KeyMapping("tecla.luvadocolapso.roda", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "tecla.luvadocolapso");
    public static final KeyMapping PROXIMO = new KeyMapping("tecla.luvadocolapso.proximo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "tecla.luvadocolapso");
}
