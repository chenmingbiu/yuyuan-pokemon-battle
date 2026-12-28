package client;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public final class Assets {

    private static final Map<String, ImageIcon> CACHE = new HashMap<String, ImageIcon>();
    private static final Map<String, Boolean> MISSING = new HashMap<String, Boolean>();

    private Assets() {
    }

    public static ImageIcon portrait(int speciesNum, String speciesName, int size) {
        return load("pokemon/small/" + fileName(speciesNum, speciesName), size);
    }

    public static ImageIcon speciesIcon(int speciesNum, String speciesName, int size) {
        return load("pokemon/icon/" + fileName(speciesNum, speciesName), size);
    }

    public static ImageIcon itemIcon(String itemId, int size) {
        return load("items/" + itemId + ".png", size);
    }

    private static String fileName(int speciesNum, String speciesName) {
        return String.format("%02d_%s.png", speciesNum, speciesName.toLowerCase());
    }

    private static ImageIcon load(String relative, int size) {
        String key = relative + "@" + size;
        ImageIcon cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (MISSING.containsKey(key)) {
            return null;
        }
        try {
            BufferedImage source = ImageIO.read(new File("assets", relative));
            if (source == null) {
                MISSING.put(key, Boolean.TRUE);
                return null;
            }
            BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = scaled.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, size, size, null);
            graphics.dispose();
            ImageIcon icon = new ImageIcon(scaled);
            CACHE.put(key, icon);
            return icon;
        } catch (Exception e) {
            MISSING.put(key, Boolean.TRUE);
            return null;
        }
    }
}
