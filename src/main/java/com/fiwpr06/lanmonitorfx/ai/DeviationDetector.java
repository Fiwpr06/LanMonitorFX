package com.fiwpr06.lanmonitorfx.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Tầng 1: Bộ phát hiện ngoại lai trực quan chạy hoàn toàn trên RAM Server (0 chi phí API).
 * Hỗ trợ 2 chế độ:
 * - PEER_CONSENSUS (khi >= 4 máy Online): Dùng khoảng cách trung vị (Median) và Robust Z-Score (MAD).
 * - GOLDEN_REFERENCE (khi đã ghim 1 máy/màn hình chuẩn): So trực tiếp từng máy với mẫu chuẩn.
 */
public final class DeviationDetector {

    private static final double MIN_MAD_SCALE = 0.04;

    public enum Mode {
        PEER_CONSENSUS,
        GOLDEN_REFERENCE,
        INSUFFICIENT_PEERS
    }

    public record SnapshotInput(String clientId, FrameFingerprint fingerprint) {}

    public record ClientScore(String clientId, double deviationScore, double robustZScore, boolean flagged) {}

    public record Report(Mode mode, double classMedian, double classMad, List<ClientScore> scores) {}

    public Report evaluate(List<SnapshotInput> rawInputs, FrameFingerprint goldenRef, AiConfig config) {
        if (rawInputs == null || rawInputs.isEmpty() || config == null) {
            return new Report(Mode.INSUFFICIENT_PEERS, 0.0, 0.0, Collections.emptyList());
        }

        List<SnapshotInput> valid = new ArrayList<>(rawInputs.size());
        for (SnapshotInput in : rawInputs) {
            if (in != null && in.clientId() != null && in.fingerprint() != null) {
                valid.add(in);
            }
        }

        if (valid.isEmpty()) {
            return new Report(Mode.INSUFFICIENT_PEERS, 0.0, 0.0, Collections.emptyList());
        }

        // Chế độ 1: So khớp với Màn hình chuẩn (Golden Reference) - hoạt động cả khi chỉ có 1-3 máy
        if (goldenRef != null) {
            List<ClientScore> scores = new ArrayList<>(valid.size());
            double threshold = config.getDeviationThreshold();
            for (SnapshotInput in : valid) {
                double dist = in.fingerprint().distanceTo(goldenRef);
                boolean flagged = dist >= threshold;
                scores.add(new ClientScore(in.clientId(), dist, 0.0, flagged));
            }
            return new Report(Mode.GOLDEN_REFERENCE, 0.0, 0.0, scores);
        }

        // Cần tối thiểu 4 máy để xác định số đông đồng đẳng (Peer Consensus) không bị đối xứng
        int n = valid.size();
        if (n < 4) {
            List<ClientScore> unflagged = new ArrayList<>(n);
            for (SnapshotInput in : valid) {
                unflagged.add(new ClientScore(in.clientId(), 0.0, 0.0, false));
            }
            return new Report(Mode.INSUFFICIENT_PEERS, 0.0, 0.0, unflagged);
        }

        // Chế độ 2: Peer Consensus - chỉ tính tam giác trên ma trận khoảng cách để giảm 50% chi phí
        double[][] dist = new double[n][n];
        for (int i = 0; i < n; i++) {
            FrameFingerprint fpI = valid.get(i).fingerprint();
            for (int j = i + 1; j < n; j++) {
                double d = fpI.distanceTo(valid.get(j).fingerprint());
                dist[i][j] = d;
                dist[j][i] = d;
            }
        }

        double[] peerMedians = new double[n];
        double[] rowBuf = new double[n - 1];
        for (int i = 0; i < n; i++) {
            int k = 0;
            for (int j = 0; j < n; j++) {
                if (i != j) {
                    rowBuf[k++] = dist[i][j];
                }
            }
            peerMedians[i] = medianOf(rowBuf);
        }

        double classMedian = medianOf(peerMedians);
        double[] absDevs = new double[n];
        for (int i = 0; i < n; i++) {
            absDevs[i] = Math.abs(peerMedians[i] - classMedian);
        }
        double classMad = medianOf(absDevs);
        double scale = Math.max(classMad, MIN_MAD_SCALE);

        double absThreshold = config.getDeviationThreshold();
        double zThreshold = config.getRobustZThreshold();

        List<ClientScore> scores = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double s = peerMedians[i];
            double z = (s - classMedian) / scale;
            boolean flagged = (s >= absThreshold) && (z >= zThreshold);
            scores.add(new ClientScore(valid.get(i).clientId(), s, z, flagged));
        }

        return new Report(Mode.PEER_CONSENSUS, classMedian, classMad, scores);
    }

    private static double medianOf(double[] values) {
        if (values == null || values.length == 0) {
            return 0.0;
        }
        double[] copy = Arrays.copyOf(values, values.length);
        Arrays.sort(copy);
        int mid = copy.length / 2;
        if (copy.length % 2 == 1) {
            return copy[mid];
        }
        return 0.5 * (copy[mid - 1] + copy[mid]);
    }
}
