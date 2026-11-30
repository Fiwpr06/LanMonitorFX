package com.fiwpr06.lanmonitorfx.ai;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

/**
 * Vector đặc trưng hình ảnh gọn nhẹ (< 2 KB) trích xuất trực tiếp từ khung hình trong RAM Server.
 * Sử dụng bản đồ biên Sobel (bất biến đảo cực Dark/Light Mode) kết hợp lược đồ màu HSV
 * để phân biệt màn hình học tập/lập trình với game, video hoặc mạng xã hội.
 */
public final class FrameFingerprint {

    private static final int NORM_WIDTH = 64;
    private static final int NORM_HEIGHT = 36;
    private static final int GRID_COLS = 16;
    private static final int GRID_ROWS = 9;
    private static final int EDGE_BINS = GRID_COLS * GRID_ROWS; // 144
    private static final int SAT_BINS = 8;
    private static final int HUE_BINS = 16;
    private static final int CHROMA_BINS = SAT_BINS + HUE_BINS; // 24

    private final long edgeDHash;
    private final float[] edgeGrid;
    private final float[] chromaHist;

    private FrameFingerprint(long edgeDHash, float[] edgeGrid, float[] chromaHist) {
        this.edgeDHash = edgeDHash;
        this.edgeGrid = edgeGrid;
        this.chromaHist = chromaHist;
    }

    public static FrameFingerprint fromJpegBytes(byte[] jpegBytes) {
        if (jpegBytes == null || jpegBytes.length == 0) {
            return null;
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpegBytes));
            return fromBufferedImage(img);
        } catch (Exception e) {
            return null;
        }
    }

    public static FrameFingerprint fromBufferedImage(BufferedImage source) {
        if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
            return null;
        }

        BufferedImage scaled = new BufferedImage(NORM_WIDTH, NORM_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, NORM_WIDTH, NORM_HEIGHT, null);
        g.dispose();

        float[][] luma = new float[NORM_HEIGHT][NORM_WIDTH];
        float[] chroma = new float[CHROMA_BINS];
        float[] hsb = new float[3];
        float satWeightSum = 0f;
        float hueWeightSum = 0f;

        for (int y = 0; y < NORM_HEIGHT; y++) {
            for (int x = 0; x < NORM_WIDTH; x++) {
                int rgb = scaled.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int gCol = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;

                luma[y][x] = 0.299f * r + 0.587f * gCol + 0.114f * b;

                Color.RGBtoHSB(r, gCol, b, hsb);
                float sat = hsb[1];
                int satIdx = Math.min(SAT_BINS - 1, (int) (sat * SAT_BINS));
                chroma[satIdx] += 1.0f;
                satWeightSum += 1.0f;

                // Chỉ tính phân bố sắc độ (Hue) cho các pixel có màu rõ rệt (saturation >= 0.25)
                if (sat >= 0.25f) {
                    int hueIdx = Math.min(HUE_BINS - 1, (int) (hsb[0] * HUE_BINS));
                    chroma[SAT_BINS + hueIdx] += sat;
                    hueWeightSum += sat;
                }
            }
        }

        if (satWeightSum > 0f) {
            for (int i = 0; i < SAT_BINS; i++) {
                chroma[i] /= satWeightSum;
            }
        }
        if (hueWeightSum > 0f) {
            for (int i = SAT_BINS; i < CHROMA_BINS; i++) {
                chroma[i] /= hueWeightSum;
            }
        }

        // Bản đồ biên Sobel (|Gx| + |Gy|) -> bất biến với Dark Mode / Light Mode
        float[][] edge = new float[NORM_HEIGHT][NORM_WIDTH];
        for (int y = 1; y < NORM_HEIGHT - 1; y++) {
            for (int x = 1; x < NORM_WIDTH - 1; x++) {
                float gx = -luma[y - 1][x - 1] + luma[y - 1][x + 1]
                        - 2f * luma[y][x - 1] + 2f * luma[y][x + 1]
                        - luma[y + 1][x - 1] + luma[y + 1][x + 1];
                float gy = -luma[y - 1][x - 1] - 2f * luma[y - 1][x] - luma[y - 1][x + 1]
                        + luma[y + 1][x - 1] + 2f * luma[y + 1][x] + luma[y + 1][x + 1];
                edge[y][x] = Math.abs(gx) + Math.abs(gy);
            }
        }

        // Lưới mật độ biên 16x9 (mỗi ô 4x4 pixel), chuẩn hóa L2
        float[] grid = new float[EDGE_BINS];
        double normSq = 0.0;
        for (int gy = 0; gy < GRID_ROWS; gy++) {
            for (int gx = 0; gx < GRID_COLS; gx++) {
                float sum = 0f;
                int yStart = gy * 4;
                int xStart = gx * 4;
                for (int dy = 0; dy < 4; dy++) {
                    for (int dx = 0; dx < 4; dx++) {
                        sum += edge[yStart + dy][xStart + dx];
                    }
                }
                int idx = gy * GRID_COLS + gx;
                grid[idx] = sum;
                normSq += (double) sum * sum;
            }
        }
        if (normSq > 1e-9) {
            float invNorm = (float) (1.0 / Math.sqrt(normSq));
            for (int i = 0; i < EDGE_BINS; i++) {
                grid[i] *= invNorm;
            }
        }

        // dHash 64-bit trên bản đồ biên thu gọn 9x8
        float[][] pooled9x8 = new float[8][9];
        for (int row = 0; row < 8; row++) {
            int y0 = (row * NORM_HEIGHT) / 8;
            int y1 = ((row + 1) * NORM_HEIGHT) / 8;
            for (int col = 0; col < 9; col++) {
                int x0 = (col * NORM_WIDTH) / 9;
                int x1 = ((col + 1) * NORM_WIDTH) / 9;
                float sum = 0f;
                int count = 0;
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        sum += edge[y][x];
                        count++;
                    }
                }
                pooled9x8[row][col] = count > 0 ? sum / count : 0f;
            }
        }

        long hash = 0L;
        int bit = 0;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (pooled9x8[row][col] > pooled9x8[row][col + 1]) {
                    hash |= (1L << bit);
                }
                bit++;
            }
        }

        return new FrameFingerprint(hash, grid, chroma);
    }

    /**
     * Tính khoảng cách tổng hợp trong [0.0, 1.0] giữa 2 khung hình.
     * Giá trị càng lớn nghĩa là bố cục và màu sắc càng khác biệt.
     */
    public double distanceTo(FrameFingerprint other) {
        if (other == null) {
            return 1.0;
        }
        double edgeGridDist = cosineDistance(this.edgeGrid, other.edgeGrid);
        double chromaDist = chromaDistance(this.chromaHist, other.chromaHist);
        double hashDist = Long.bitCount(this.edgeDHash ^ other.edgeDHash) / 64.0;

        double combined = 0.40 * edgeGridDist + 0.35 * chromaDist + 0.25 * hashDist;
        return Math.max(0.0, Math.min(1.0, combined));
    }

    private static double cosineDistance(float[] a, float[] b) {
        double dot = 0.0;
        double sumA = 0.0;
        double sumB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            sumA += Math.abs(a[i]);
            sumB += Math.abs(b[i]);
        }
        if (sumA < 1e-6 && sumB < 1e-6) {
            return 0.0;
        }
        if (sumA < 1e-6 || sumB < 1e-6) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - dot));
    }

    private static double chromaDistance(float[] a, float[] b) {
        double satL1 = 0.0;
        for (int i = 0; i < SAT_BINS; i++) {
            satL1 += Math.abs(a[i] - b[i]);
        }
        double satDist = Math.min(1.0, 0.5 * satL1);

        double hueSumA = 0.0;
        double hueSumB = 0.0;
        double hueL1 = 0.0;
        for (int i = SAT_BINS; i < CHROMA_BINS; i++) {
            hueSumA += a[i];
            hueSumB += b[i];
            hueL1 += Math.abs(a[i] - b[i]);
        }
        double hueDist;
        if (hueSumA < 1e-6 && hueSumB < 1e-6) {
            hueDist = 0.0;
        } else if (hueSumA < 1e-6 || hueSumB < 1e-6) {
            hueDist = 1.0;
        } else {
            hueDist = Math.min(1.0, 0.5 * hueL1);
        }

        return 0.60 * satDist + 0.40 * hueDist;
    }
}
