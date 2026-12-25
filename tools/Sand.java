import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Draws the dark sand image. Usage: java tools/Sand.java apps/audio-only/res/drawable-nodpi/sand.jpg */
public class Sand {
    static final int W = 1920, H = 1080;
    static final double[][] GRID = new double[64][64];

    static double noise(double x, double y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = GRID[yi & 63][xi & 63], b = GRID[yi & 63][(xi + 1) & 63];
        double c = GRID[(yi + 1) & 63][xi & 63], d = GRID[(yi + 1) & 63][(xi + 1) & 63];
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    public static void main(String[] args) throws Exception {
        Random random = new Random(7);
        for (double[] row : GRID) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        double[] light = new double[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double u = x / 1080.0, v = y / 1080.0;
                double warp = noise(u * 2.2 + 5, v * 2.2 + 9) * 1.5 + noise(u * 5 + 20, v * 5 + 3) * 0.35;
                double t = (u * 0.55 + v * 1.05) * 8.5 + warp * 1.7;
                double phase = t - Math.floor(t);
                double ridge = phase < 0.72 ? Math.pow(phase / 0.72, 2.6) : Math.pow((1 - phase) / 0.28, 1.4);
                double fade = Math.max(0, Math.min(1, 1.15 - (u * 0.42 + v * 0.5)));
                light[y * W + x] = 7 + ridge * 40 * fade + 9 * fade + random.nextGaussian() * 2.6;
            }
        }
        for (int i = 0; i < 9000; i++) {
            double x = random.nextDouble() * W, y = random.nextDouble() * H;
            double near = (x / W + y / H) / 2;
            if (random.nextDouble() > 0.15 + near) {
                continue;
            }
            double r = 0.5 + random.nextDouble() * 0.5 + (random.nextInt(40) == 0 ? near * 1.4 : 0);
            double power = 30 + Math.pow(random.nextDouble(), 3) * 170;
            for (int py = (int) y - 3; py <= y + 3; py++) {
                for (int px = (int) x - 3; px <= x + 3; px++) {
                    if (px >= 0 && py >= 0 && px < W && py < H) {
                        double d = ((px - x) * (px - x) + (py - y) * (py - y)) / (r * r);
                        light[py * W + px] += power * Math.exp(-d);
                    }
                }
            }
        }
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < light.length; i++) {
            int g = (int) Math.max(0, Math.min(225, light[i]));
            image.setRGB(i % W, i / W, g << 16 | g << 8 | g);
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.86f);
        File file = new File(args[0]);
        file.delete();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        }
        writer.dispose();
    }
}
