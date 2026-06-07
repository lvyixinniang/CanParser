import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * 多线程模拟CAN数据采集系统
 * 生产者线程：模拟硬件不断发送CAN帧
 * 消费者线程（main）：解析CAN帧并记录日志
 * 中间队列：模拟真实系统的数据缓冲
 * @author hc
 * @date
 **/
public class third {

    // 共享队列，模拟CAN总线数据缓冲
    private static final BlockingQueue<String> canFrameQueue = new LinkedBlockingQueue<>();

    // 控制生产者是否继续运行
    private static volatile boolean running = true;

    public static void main(String[] args) {

        // 启动生产者线程（模拟硬件CAN数据源）
        Thread producer = new Thread(() -> {
            Random random = new Random();
            int frameCount = 0;

            while (running && frameCount < 20) {
                try {
                    // 模拟CAN帧到达间隔（随机200-800ms）
                    Thread.sleep(200 + random.nextInt(600));

                    // 生成一条模拟CAN帧
                    String hexFrame = CanDataGenerator.generateFrame(random);

                    // 放入共享队列
                    canFrameQueue.put(hexFrame);

                    frameCount++;
                    System.out.println("生产者：CAN帧已生成，发送 编号：" + frameCount + "帧数据到队列");

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }

            running = false;
            System.out.println("[生产者] 已停止，共发送" + frameCount + "帧数据\\n");
        }, "CAN-Producer-Thread");

        // 启动生产者
        producer.start();

        // 主线程作为消费者 (模拟数据解析模块)
        try (PrintWriter writer = new PrintWriter(new FileWriter("can_system_output.txt"))) {

            int parsedCount = 0;

            while (running || canFrameQueue.isEmpty()) {
                // 从队列中取出CAN帧，最多等待1秒
                String hexFrame = canFrameQueue.poll();

                if (hexFrame != null) {
                    // 解析
                    int flag = CanDataParser.parseFlag(hexFrame);
                    int speed = CanDataParser.parseSpeed(hexFrame);

                    parsedCount++;
                    String result = "第" + parsedCount + "帧 | 标志位: " + flag
                            + " | 车速: " + speed + " km/h";
                    System.out.println("[消费者] 解析: " + result);
                    writer.println(result);
                }
            }

            System.out.println("\n========== 系统运行完毕 ==========");
            System.out.println("共解析帧数: " + parsedCount);
            System.out.println("结果已保存到: can_system_output.txt");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * CAN数据生成器
     * 职责：生成符合规范的模拟CAN帧
     */
    class CanDataGenerator {

        /**
         * 生成一条随机的CAN帧
         */
        public static String generateFrame(Random random) {
            int flag = random.nextInt(8); // 0 - 7
            int speed = random.nextInt(256); // 0 -255

            // 构造第40字节：高3位 标志位 低5位 车速 一个两个字节
            int byte40 = (flag << 5) | ((speed >> 8) & 0x1F);
            int byte41 = speed & 0xFF;

            // 构造完整64字节CAN帧（128个十六进制字符）
            StringBuilder frame = new StringBuilder();
            for (int i = 0; i < 39; i++) {
                frame.append("00");
            }
            frame.append(String.format("%02X", byte40));
            frame.append(String.format("%02X", byte41));
            while (frame.length() < 128) {
                frame.append("00");
            }

            return frame.toString();
        }
    }

    /**
     * CAN数据解析器
     * 职责：从CAN帧中提取标志位和车速
     */
    class CanDataParser {

        /**
         * 解析标志位（第40字节的高3位）
         */
        public static int parseFlag(String hexFrame) {
            int byteIndex40 = 39 * 2;  // 第40字节起始字符索引
            int byte40 = Integer.parseInt(
                    hexFrame.substring(byteIndex40, byteIndex40 + 2), 16
            );
            return (byte40 >> 5) & 0x07;
        }

        /**
         * 解析车速（第40字节低5位 + 第41字节，共13位）
         */
        public static int parseSpeed(String hexFrame) {
            int byteIndex40 = 39 * 2;
            int byteIndex41 = 40 * 2;
            int byte40 = Integer.parseInt(
                    hexFrame.substring(byteIndex40, byteIndex40 + 2), 16
            );
            int byte41 = Integer.parseInt(
                    hexFrame.substring(byteIndex41, byteIndex41 + 2), 16
            );
            return ((byte40 & 0x1F) << 8) | byte41;
        }
    }
}
