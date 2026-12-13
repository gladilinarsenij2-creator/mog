package dev.mog.client.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

public final class HudEditor {
   private HudLayout.El drag;
   private int offX;
   private int offY;
   private static final int SNAP = 5;
   public static Consumer openModule;
   public static int handTab;
   public static Runnable openHandSettings;
   private boolean handDrag;
   private double hx;
   private double hy;
   private int[] tabRect;
   private int[] skinRect;
   private int[] vmRect;
   public static Runnable openSkins;
   private static final HudEditor CHAT = new HudEditor();
   private static boolean chatWasDown;
   private static long handArmed;
   public static boolean showAll;
   private static boolean grid;
   private static final int STEP = 12;
   private final List ghosts = new ArrayList();

   public void render(Gx var1, int var2, int var3) {
      float var4 = HudLayout.K;
      var1.k = var4;
      var1.push(var4);
      int var5 = (int)((float)var2 / var4);
      int var6 = (int)((float)var3 / var4);

      try {
         this.draw(var1, var5, var6);
      } finally {
         var1.pop();
      }

   }

   private void draw(Gx var1, int var2, int var3) {
      int var4 = var1.w();
      int var5 = var1.h();
      var1.fill(0, 0, var4, var5, 0x30090F18);
      if (grid) {
         for (int x = STEP; x < var4; x += STEP) var1.fill(x, 0, x + 1, var5, 0x1678E2F0);
         for (int y = STEP; y < var5; y += STEP) var1.fill(0, y, var4, y + 1, 0x1678E2F0);
      }
      var1.fill(var4 / 2, 0, var4 / 2 + 1, var5, 0x1978E2F0);
      var1.fill(0, var5 / 2, var4, var5 / 2 + 1, 0x1978E2F0);
      long var6 = System.currentTimeMillis();
      this.ghosts.clear();
      ArrayList<int[]> var8 = new ArrayList<>();

      for(HudLayout.El var10 : HudLayout.ALL.values()) {
         if (var6 - var10.seen <= 1500L && var10.w > 0) {
            var8.add(new int[]{var10.x, var10.y, var10.w, var10.h});
         }
      }

      Iterator var17 = HudLayout.ALL.values().iterator();

      while(true) {
         boolean var11;
         HudLayout.El var19;
         while(true) {
            if (!var17.hasNext()) {
               this.handBar(var1, var2, var3, var5 - 40);
               String var18 = "Дизайн HUD    ·    G — сетка    ·    A — " + (showAll ? "скрыть выключенные" : "показать все") + "  ·  R — сбросить всё  ·  Esc — готово";
               if (var1.width(var18) + 16 > var4) var18 = "Дизайн HUD   ·   G сетка   ·   A все   ·   Esc готово";
               int var20 = var1.width(var18) + 16;
               var1.round(var4 / 2 - var20 / 2, var5 - 58, var20, 14, -804187882);
               var1.text(var18, var4 / 2 - var20 / 2 + 8, var5 - 55, 0xFFE5EEF5);
               return;
            }

            var19 = (HudLayout.El)var17.next();
            var11 = var6 - var19.seen > 1500L && var19 != this.drag;
            if (!var11) {
               break;
            }

            if (showAll) {
               HudLayout.ghost(var19);
               this.ghosts.add(var19);
               boolean var12 = var19.a == HudLayout.A.BL || var19.a == HudLayout.A.BR || var19.a == HudLayout.A.BC;

               for(int var13 = 0; var13 < 24; ++var13) {
                  int[] var14 = null;

                  for(int[] var16 : var8) {
                     if (var19.x < var16[0] + var16[2] && var19.x + var19.w > var16[0] && var19.y < var16[1] + var16[3] && var19.y + var19.h > var16[1]) {
                        var14 = var16;
                        break;
                     }
                  }

                  if (var14 == null) {
                     break;
                  }

                  var19.y = var12 ? var14[1] - var19.h - HudLayout.GAP : var14[1] + var14[3] + HudLayout.GAP;
                  if (var19.y < 0 || var19.y + var19.h > var5) {
                     var19.y = Math.max(0, Math.min(var5 - var19.h, var19.y));
                     var19.x = var19.x > var4 / 2 ? var14[0] - var19.w - HudLayout.GAP : var14[0] + var14[2] + HudLayout.GAP;
                  }
               }

               var8.add(new int[]{var19.x, var19.y, var19.w, var19.h});
               Module var22 = module(var19.id);
               boolean var24 = var22 != null && !var22.on();
               var1.round(var19.x, var19.y, var19.w, var19.h, 1611665429);
               int var26 = var24 ? -7633248 : -3159072;
               if (var19.w > var1.width(var19.title) + 4) {
                  var1.text(var19.title, var19.x + 3, var19.y + 3, var26);
               }

               if (var19.h >= 22 && var19.w > 40) {
                  var1.text(var24 ? "выкл · ПКМ" : "нет данных", var19.x + 3, var19.y + 13, -9474944);
               }
               break;
            }
         }

         boolean var21 = var19 == this.drag || var2 >= var19.x && var2 < var19.x + var19.w && var3 >= var19.y && var3 < var19.y + var19.h;
         if (var21 && (this.drag == null || this.drag == var19))
            HitHud.handles(var1, var19.x, var19.y, var19.w, var19.h);
         if (var21) {
            String var10000 = var19.title;
            String var25 = var10000 + "  " + Math.round(var19.s * 100.0F) + "%   X " + var19.x + "   Y " + var19.y;
            int var27 = var1.width(var25) + 8;
            int var28 = var19.y > 14 ? var19.y - 13 : var19.y + var19.h + 2;
            int tipX = Math.max(0, Math.min(var4 - var27, var19.x));
            var1.round(tipX, var28, var27, 11, -267316970);
            var1.text(var25, tipX + 4, var28 + 2, -1447950);
         }
      }
   }

   private static void openPlateSettings(String var0) {
      String var10000;
      switch (var0) {
         case "armor" -> var10000 = "armor_hud";
         case "inventory" -> var10000 = "inventory_hud";
         case "music_card" -> var10000 = "launcher_music";
         default -> var10000 = var0;
      }

      String var1 = var10000;

      try {
         Module var2 = Modules.get(var1);
         if (var2 != null && openModule != null) {
            openModule.accept(var2);
         }
      } catch (Throwable var4) {
      }

   }

   private static void pill(Gx var0, int var1, int var2, int var3, int var4, int var5) {
      int var6 = RoundRect.radius;
      RoundRect.radius = 64;

      try {
         var0.round(var1, var2, var3, var4, var5);
      } finally {
         RoundRect.radius = var6;
      }

   }

   private void handBar(Gx var1, int var2, int var3, int var4) {
      String var5 = handTab == 0 ? "Основная рука" : "Вторая рука";
      String[][] var6 = new String[][]{{"ЛКМ", "Двигать"}, {"Колесо", "Размер"}, {"ПКМ", "Настройки"}, {"СКМ", "Сброс"}};
      byte var7 = 22;
      byte var8 = 16;
      byte var9 = 3;
      int var10 = 22 + var1.width(var5) + 9;
      int var11 = var9 + var10 + 8;

      for(String[] var15 : var6) {
         var11 += var1.width(var15[0]) + 12 + 5 + var1.width(var15[1]) + 10;
      }

      String var33 = "Углы и предметы";
      int var34 = var1.width(var33) + 14;
      var11 += var34 + 6;
      var11 += var9 - 4;
      int var35 = var1.w() / 2 - var11 / 2;
      int var36 = var4 - 4;
      pill(var1, var35 - 1, var36 - 1, var11 + 2, var7 + 2, 822083583);
      pill(var1, var35, var36, var11, var7, -267251688);
      int var16 = var35 + var9;
      int var17 = var36 + (var7 - var8) / 2;
      boolean var18 = var2 >= var16 && var2 < var16 + var10 && var3 >= var17 && var3 < var17 + var8;
      pill(var1, var16, var17, var10, var8, var18 ? 0xFF24798B : 0xFF195B70);
      Icons.draw(var1, "check", var16 + 7, var17 + 4, -1);
      var1.text(var5, var16 + 8 + 10 + 4, var17 + 4, -1);
      this.tabRect = new int[]{var16, var17, var10, var8};
      this.skinRect = null;
      int var19 = var16 + var10 + 8;

      for(String[] var23 : var6) {
         int var24 = var1.width(var23[0]) + 12;
         pill(var1, var19, var17, var24, var8, 1442840575);
         pill(var1, var19 + 1, var17 + 1, var24 - 2, var8 - 2, -14409172);
         var1.text(var23[0], var19 + 6, var17 + 4, -855816);
         var1.text(var23[1], var19 + var24 + 5, var17 + 4, -2500892);
         var19 += var24 + 5 + var1.width(var23[1]) + 10;
      }

      boolean var37 = var2 >= var19 && var2 < var19 + var34 && var3 >= var17 && var3 < var17 + var8;
      pill(var1, var19, var17, var34, var8, ViewModel.open ? -8626945 : (var37 ? 1895825407 : 1090519039));
      var1.text(var33, var19 + 7, var17 + 4, -1);
      this.vmRect = new int[]{var19, var17, var34, var8};
      int var38 = var1.w();
      int var39 = var1.h();
      boolean var40 = handAt((double)var2, (double)var3, var38, var39) >= 0;
      if (var40 || this.handDrag) {
         int var41 = this.handDrag ? handTab : handAt((double)var2, (double)var3, var38, var39);
         int var25 = var41 == 0 ? (int)((double)var38 * 0.58) : (int)((double)var38 * 0.02);
         int var26 = (int)((double)var38 * 0.4);
         int var27 = (int)((double)var39 * 0.42);
         int var28 = (int)((double)var39 * (double)0.5F);
         HitHud.handles(var1, var25, var27, var26, var28);
         String var30 = var41 == 0 ? "Основная рука" : "Вторая рука";
         var1.round(var25 + 4, var27 + 4, var1.width(var30) + 8, 11, -267316970);
         var1.text(var30, var25 + 8, var27 + 6, -1447950);
      }

   }

   private static int handAt(double var0, double var2, int var4, int var5) {
      if (!(var2 < (double)var5 * 0.42) && !(var2 > (double)var5 * 0.92)) {
         if (var0 > (double)var4 * 0.58) {
            return 0;
         } else {
            return var0 < (double)var4 * 0.42 ? 1 : -1;
         }
      } else {
         return -1;
      }
   }

   private static Module hm() {
      return Modules.get("custom_hand");
   }

   private static String k(String var0) {
      return handTab == 0 ? var0 : "o" + var0;
   }

   private boolean handClick(double var1, double var3, int var5, int var6, int var7) {
      if (this.skinRect != null && var1 >= (double)this.skinRect[0] && var1 < (double)(this.skinRect[0] + this.skinRect[2]) && var3 >= (double)this.skinRect[1] && var3 < (double)(this.skinRect[1] + this.skinRect[3])) {
         if (openSkins != null) {
            openSkins.run();
         }

         return true;
      } else if (this.vmRect != null && var1 >= (double)this.vmRect[0] && var1 < (double)(this.vmRect[0] + this.vmRect[2]) && var3 >= (double)this.vmRect[1] && var3 < (double)(this.vmRect[1] + this.vmRect[3])) {
         ViewModel.open = !ViewModel.open;
         Module var14 = hm();
         if (ViewModel.open && !var14.on()) {
            var14.set(true);
         }

         return true;
      } else if (this.tabRect != null && var1 >= (double)this.tabRect[0] && var1 < (double)(this.tabRect[0] + this.tabRect[2]) && var3 >= (double)this.tabRect[1] && var3 < (double)(this.tabRect[1] + this.tabRect[3])) {
         handTab = 1 - handTab;
         return true;
      } else {
         int var8 = handAt(var1, var3, var6, var7);
         if (var8 < 0) {
            return false;
         } else {
            handTab = var8;
            Module var9 = hm();
            if (!var9.on()) {
               var9.set(true);
            }

            if (var5 == 0) {
               this.handDrag = true;
               this.hx = var1;
               this.hy = var3;
               return true;
            } else if (var5 == 1) {
               if (openHandSettings != null) {
                  openHandSettings.run();
               }

               return true;
            } else if (var5 != 2) {
               return false;
            } else {
               for(String var13 : new String[]{"x", "y", "z"}) {
                  var9.s(k(var13)).num = (double)0.0F;
               }

               var9.s(k("scale")).num = (double)1.0F;
               Modules.save();
               Mc.notify((handTab == 0 ? "Основная" : "Вторая") + " рука на месте");
               return true;
            }
         }
      }
   }

   private void handDragged(double var1, double var3, int var5, int var6) {
      Module var7 = hm();
      double var8 = (var1 - this.hx) / (double)var5 * 2.2;
      double var10 = (var3 - this.hy) / (double)var6 * 1.6;
      this.hx = var1;
      this.hy = var3;
      Setting var12 = var7.s(k("x"));
      Setting var13 = var7.s(k("y"));
      double var14 = handTab == 0 ? (double)1.0F : (double)-1.0F;
      var12.num = Math.max(var12.min, Math.min(var12.max, var12.num + var8 * var14));
      var13.num = Math.max(var13.min, Math.min(var13.max, var13.num - var10));
   }

   private boolean handScroll(double var1, double var3, double var5, int var7, int var8) {
      int var9 = handAt(var1, var3, var7, var8);
      if (var9 < 0) {
         return false;
      } else {
         handTab = var9;
         Module var10 = hm();
         if (!var10.on()) {
            var10.set(true);
         }

         Setting var11 = var10.s(k("scale"));
         var11.num = Math.max(var11.min, Math.min(var11.max, (double)Math.round((var11.num + (var5 > (double)0.0F ? 0.05 : -0.05)) * (double)100.0F) / (double)100.0F));
         Modules.save();
         return true;
      }
   }

   public static void chatRender(Gx var0, int var1, int var2) {
      if (Modules.on("chat_editor")) {
         float var3 = HudLayout.K;
         var0.k = var3;
         var0.push(var3);

         try {
            int var4 = (int)((float)var1 / var3);
            int var5 = (int)((float)var2 / var3);
            int var6 = var0.w();
            int var7 = var0.h();
            long var8 = System.currentTimeMillis();

            for(HudLayout.El var11 : HudLayout.ALL.values()) {
               if (var8 - var11.seen <= 1500L || var11 == CHAT.drag) {
                  boolean var12 = var11 == CHAT.drag || var4 >= var11.x && var4 < var11.x + var11.w && var5 >= var11.y && var5 < var11.y + var11.h;
                  if (var12) {
                     HitHud.handles(var0, var11.x, var11.y, var11.w, var11.h);
                  }
               }
            }

            CHAT.handBar(var0, var4, var5, var7 - 46);
            ViewModel.render(var0, var4, var5, handTab);
            boolean var17 = Mc.mouseDown(0);
            if (var17 && ViewModel.dragging()) {
               ViewModel.drag((double)var4, handTab);
            } else if (!var17 && ViewModel.dragging()) {
               ViewModel.release();
            }

            if (var17 && (CHAT.handDrag || CHAT.drag != null)) {
               if (CHAT.handDrag) {
                  CHAT.handDragged((double)var4, (double)var5, var6, var7);
               } else {
                  CHAT.dragged((double)var1, (double)var2, (int)((float)var6 * var3), (int)((float)var7 * var3));
               }
            } else if (!var17 && chatWasDown) {
               if (CHAT.handDrag) {
                  CHAT.handDrag = false;
                  Modules.save();
               }

               CHAT.released();
            }

            chatWasDown = var17;
         } finally {
            var0.pop();
         }

      }
   }

   public static boolean chatClick(double var0, double var2, int var4, int var5, int var6) {
      if (!Modules.on("chat_editor")) {
         return false;
      } else {
         double var7 = var0 / (double)HudLayout.K;
         double var9 = var2 / (double)HudLayout.K;
         int var11 = (int)((float)var5 / HudLayout.K);
         int var12 = (int)((float)var6 / HudLayout.K);
         if (var2 > (double)(var6 - 16)) {
            return false;
         } else if (ViewModel.click(var7, var9, var4, handTab)) {
            chatWasDown = true;
            return true;
         } else if (CHAT.at(var7, var9) != null) {
            CHAT.click(var0, var2, var4);
            chatWasDown = true;
            return true;
         } else if (handAt(var7, var9, var11, var12) == 1 && var0 < (double)340.0F) {
            return false;
         } else if (CHAT.handClick(var7, var9, var4, var11, var12)) {
            chatWasDown = true;
            handArmed = System.currentTimeMillis();
            return true;
         } else {
            return false;
         }
      }
   }

   public static boolean chatScroll(double var0, double var2, double var4, int var6, int var7) {
      if (!Modules.on("chat_editor")) {
         return false;
      } else {
         double var8 = var0 / (double)HudLayout.K;
         double var10 = var2 / (double)HudLayout.K;
         int var12 = (int)((float)var6 / HudLayout.K);
         int var13 = (int)((float)var7 / HudLayout.K);
         if (ViewModel.over(var8, var10)) {
            return true;
         } else if (CHAT.at(var8, var10) != null) {
            return CHAT.scrolled(var0, var2, var4);
         } else if (handAt(var8, var10, var12, var13) == 1 && var0 < (double)340.0F) {
            return false;
         } else if (System.currentTimeMillis() - handArmed > 8000L) {
            return false;
         } else {
            handArmed = System.currentTimeMillis();
            return CHAT.handScroll(var8, var10, var4, var12, var13);
         }
      }
   }

   private static Module module(String var0) {
      String var10000;
      switch (var0) {
         case "armor" -> var10000 = "armor_hud";
         case "inventory" -> var10000 = "inventory_hud";
         case "music_card" -> var10000 = "launcher_music";
         default -> var10000 = var0;
      }

      String var1 = var10000;

      try {
         return Modules.get(var1);
      } catch (Throwable var4) {
         return null;
      }
   }

   private HudLayout.El at(double var1, double var3) {
      long var5 = System.currentTimeMillis();
      HudLayout.El var7 = null;

      for(HudLayout.El var9 : HudLayout.ALL.values()) {
         if ((var5 - var9.seen < 1500L || this.ghosts.contains(var9)) && var1 >= (double)var9.x && var1 < (double)(var9.x + var9.w) && var3 >= (double)var9.y && var3 < (double)(var9.y + var9.h)) {
            var7 = var9;
         }
      }

      return var7;
   }

   public boolean click(double var1, double var3, int var5) {
      double var6 = var1 / (double)HudLayout.K;
      double var8 = var3 / (double)HudLayout.K;
      HudLayout.El var10 = this.at(var6, var8);
      if (var10 == null) {
         this.handClick(var6, var8, var5, (int)((float)Mc.guiW() / HudLayout.K), (int)((float)Mc.guiH() / HudLayout.K));
         return true;
      } else if (var5 == 2) {
         HudLayout.reset(var10);
         HudLayout.save();
         return true;
      } else if (var5 == 1) {
         openPlateSettings(var10.id);
         return true;
      } else {
         this.drag = var10;
         this.offX = (int)var6 - var10.x;
         this.offY = (int)var8 - var10.y;
         return true;
      }
   }

   public void dragged(double var1, double var3, int var5, int var6) {
      double var7 = var1 / (double)HudLayout.K;
      double var9 = var3 / (double)HudLayout.K;
      int var11 = (int)((float)var5 / HudLayout.K);
      int var12 = (int)((float)var6 / HudLayout.K);
      if (this.handDrag) {
         this.handDragged(var7, var9, var11, var12);
      } else if (this.drag != null) {
         int var13 = (int)var7 - this.offX;
         int var14 = (int)var9 - this.offY;
         int var15 = this.drag.w;
         int var16 = this.drag.h;
         int[] var17 = new int[]{HudLayout.M, var11 - HudLayout.M - var15, var11 / 2 - var15 / 2};
         int[] var18 = new int[]{HudLayout.M, var12 - HudLayout.M - var16, var12 / 2 - var16 / 2};

         for(int var22 : var17) {
            if (Math.abs(var13 - var22) < 5) {
               var13 = var22;
            }
         }

         for(int var30 : var18) {
            if (Math.abs(var14 - var30) < 5) {
               var14 = var30;
            }
         }

         long var26 = System.currentTimeMillis();

         for(HudLayout.El var31 : HudLayout.ALL.values()) {
            if (var31 != this.drag && var26 - var31.seen <= 1500L) {
               if (Math.abs(var13 - var31.x) < 5) {
                  var13 = var31.x;
               }

               if (Math.abs(var13 + var15 - (var31.x + var31.w)) < 5) {
                  var13 = var31.x + var31.w - var15;
               }

               if (Math.abs(var14 - (var31.y + var31.h + HudLayout.GAP)) < 5) {
                  var14 = var31.y + var31.h + HudLayout.GAP;
               }

               if (Math.abs(var14 + var16 + HudLayout.GAP - var31.y) < 5) {
                  var14 = var31.y - var16 - HudLayout.GAP;
               }

               if (Math.abs(var14 - var31.y) < 5) {
                  var14 = var31.y;
               }
            }
         }

         var13 = Math.max(0, Math.min(var11 - var15, var13));
         var14 = Math.max(0, Math.min(var12 - var16, var14));
         if (grid) {
            var13 = Math.round(((int)var7 - this.offX) / (float)STEP) * STEP;
            var14 = Math.round(((int)var9 - this.offY) / (float)STEP) * STEP;
         }
         HudLayout.place(this.drag, var13, var14);
      }
   }

   public boolean scrolled(double var1, double var3, double var5) {
      HudLayout.El var7 = this.at(var1 / (double)HudLayout.K, var3 / (double)HudLayout.K);
      if (var7 == null && var5 != (double)0.0F) {
         this.handScroll(var1 / (double)HudLayout.K, var3 / (double)HudLayout.K, var5, (int)((float)Mc.guiW() / HudLayout.K), (int)((float)Mc.guiH() / HudLayout.K));
         return true;
      } else if (var7 != null && var5 != (double)0.0F) {
         var7.s = Math.max(0.4F, Math.min(2.5F, (float)Math.round((var7.s + (var5 > (double)0.0F ? 0.05F : -0.05F)) * 100.0F) / 100.0F));
         HudLayout.save();
         return true;
      } else {
         return true;
      }
   }

   public void released() {
      if (this.handDrag) {
         this.handDrag = false;
         Modules.save();
      }

      if (this.drag != null) {
         this.drag = null;
         HudLayout.save();
      }

   }

   public boolean key(int var1) {
      if (var1 == 71) { grid = !grid; return true; }
      if (var1 == 65) {
         showAll = !showAll;
         return true;
      } else if (var1 == 82) {
         HudLayout.resetAll();
         Mc.notify("HUD вернулся на места по умолчанию");
         return true;
      } else {
         return false;
      }
   }
}
