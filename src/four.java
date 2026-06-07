import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * 车载CAN数据采集与解析系统
 *
 * 架构说明：
 * - 生产者线程：模拟CAN硬件，持续发送数据帧
 * - 消费者线程：解析数据帧，输出车速与标志位
 * - 共享队列：模拟真实系统的数据缓冲机制（削峰填谷）
 *
 * 技术栈：Java 多线程、BlockingQueue、位运算、文件日志
 * @author hc
 * @date
 **/
public class four {

    // 系统配置
    private static final int TOTAL_FRAMES = 20; //模拟采集总数
    private static final int QUEUE_CAPACITY = 100; // 队列容量（缓冲能力）
    private static final int PRODUCER_MIN_INTERVAL = 200; // 生产者最小间隔（ms）
    private static final int PRODUCER_MAX_INTERVAL = 800; // 生产者最大间隔（ms）

    // 共享队列（削峰填谷的核心）
    private static final BlockingQueue<String> canFrameQueue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);

    // 系统运行状态
    private static volatile boolean running = true;
    private static volatile int errorCount = 0;
    private static volatile int totalProduced = 0;
    private static volatile int totalConsumed = 0;

    // 日志工具
    private static final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss.SSSS");

    public static void main(String[] args) {
        log("========== 车载CAN数据采集系统启动 ==========");
        log("配置：总帧数=" + TOTAL_FRAMES + "，队列容量=" + QUEUE_CAPACITY);

        // 启动生产者线程
        Thread producer = new Thread(() -> {
            Random random = new Random();
            while (running && totalProduced < TOTAL_FRAMES) {
                try {
                    // 模拟硬件发送间隔
                    int interval = PRODUCER_MIN_INTERVAL + random.nextInt(PRODUCER_MAX_INTERVAL
                     - PRODUCER_MIN_INTERVAL);
                    Thread.sleep(interval);

                    // 生成CAN帧
                    String hexFrame = CanDataGenerator.generateFrame(random);

                    // 放入队列（如果队列满，会阻塞等待，模拟背压机制）
                    boolean offered = canFrameQueue.offer(hexFrame);
                    if (!offered) {
                        logError("队列已满，帧丢失！当前队列大小：" + canFrameQueue.size());
                        errorCount++;
                        continue;
                    }

                    totalProduced++;
                    logDebug("生产者 -> 队列 | 第" +
                            totalProduced + "帧 | 队列大小=" + canFrameQueue.size());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logError("生产者线程被中断");
                    break;
                } catch (Exception e) {
                    logError("生产者发生未知异常：" + e.getMessage());
                    errorCount++;
                }
            }
            running = false;
            log("生产者线程已停止，共生产：" + totalProduced + "帧");
        }, "CAN-Producer");

        producer.start();

        // 装饰器模式 ：
        // FileWriter提供了“写入到文件” 这个基础能力，而 PrintWriter在其之上提供了“方便地格式化输出” 这个增强能力
        // 主线程作为消费者
        try (PrintWriter writer = new PrintWriter(new FileWriter("can_system_output.log"))) {
            writer.println("时间 | 帧序号 | 标志位 | 车速(km/h) | 原始数据");
            writer.println("------------------------------------------------------------");

            while (running || !canFrameQueue.isEmpty()) {
                try {
                    String hexFrame = canFrameQueue.poll();
                    if (hexFrame == null) {
                        continue;
                    }

                    // 解析
                    CanDataParser.ParseResult result = CanDataParser.parse(hexFrame);
                    totalConsumed++;

                    if (result.isValid) {
                        String output = String.format("%s | 第%d帧 | %d | %d km/h | %s...",
                                sdf.format(new Date()),
                                totalConsumed,
                                result.flag,
                                result.speed,
                                hexFrame.substring(78, 82));

                        System.out.println("[消费者] " + output);
                        writer.println(output);

                    } else {
                        logError("解析失败，帧数据异常：" + hexFrame.substring(78, 82));
                        errorCount++;
                    }
                } catch (Exception e) {
                    logError("消费者发生异常：" + e.getMessage());
                    errorCount++;
                }
            }

            // 输出系统运行报告
            writer.println();
            writer.println("========== 系统运行报告 ==========");
            writer.println("总生产帧数：" + totalProduced);
            writer.println("总消费帧数：" + totalConsumed);
            writer.println("异常次数：" + errorCount);
            writer.println("队列最大容量：" + QUEUE_CAPACITY);

            log("========== 系统运行完毕 ==========");
            log("报告：生产" + totalProduced + "帧，消费" + totalConsumed + "帧，异常" + errorCount + "次");

        } catch (IOException e) {
            logError("无法创建日志文件：" + e.getMessage());
        }
    }

    private static void log(String msg) {
        System.out.println("[" + sdf.format(new Date()) + "]" + msg);
    }

    private static void logDebug(String msg) {
        // 生产者的高频日志，可以注释掉以减少输出
        // System.out.println("[" + sdf.format(new Date()) + " DEBUG] " + msg);
    }

    private static void logError(String msg) {
        System.err.println("[" + sdf.format(new Date()) + " ERROR] " + msg);
    }

    /**
     * CAN数据生成器
     */
    class CanDataGenerator {
        public static String generateFrame(Random random) {
            int speed = random.nextInt(256);
            int flag = random.nextInt(8);
            int byte40 = (flag << 5) | ((speed >> 8) & 0x1F);
            int byte41 = speed & 0xFF;
            StringBuilder frame = new StringBuilder();
            for (int i = 0; i < 39; i++) {
                frame.append("00");
            }
            frame.append(String.format("%02X", byte40));
            frame.append(String.format("%02X", byte41));
            while (frame.length() < 128) {
                frame.append("0");
            }
            return frame.toString();
        }
    }

    /**
     * CAN数据解析器
     */
    class CanDataParser {

        static class ParseResult {
            int flag;
            int speed;
            boolean isValid;

            ParseResult(int flag, int speed, boolean isValid) {
                this.flag = flag;
                this.speed = speed;
                this.isValid = isValid;
            }
        }

        public static ParseResult parse(String hexFrame) {
            try {
                if (hexFrame == null || hexFrame.length() < 82) {
                    return new ParseResult(0, 0, false);
                }
                int byte40 = Integer.parseInt(hexFrame.substring(78, 80), 16);
                int byte41 = Integer.parseInt(hexFrame.substring(80, 82), 16);
                int flag = (byte40 >> 5) & 0x07;
                int speed = ((byte40 & 0x1F) << 8) | byte41;
                return new ParseResult(flag, speed, true);
            } catch (Exception e) {
                return new ParseResult(0, 0, false);
            }
        }

        // 保留之前的单个解析方法，供需要时调用
        public static int parseFlag(String hexFrame) {
            return parse(hexFrame).flag;
        }

        public static int parseSpeed(String hexFrame) {
            return parse(hexFrame).speed;
        }
    }
}
