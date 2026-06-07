import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Random;

/**
 * @author hc
 * @date
 **/
public class second {

/**
 * 模拟CAN车速数据流解析器
 * 功能：模拟连续接收10条CAN帧，解析出车速，并保存到文件
 */
    public static void main(String[] args) {
        // 准备一个文件，用于保存解析结果
        String fileName = "can_data_output.txt";

        try (PrintWriter writer = new PrintWriter(new FileWriter(fileName))) {
            // 模拟连续接收10条CAN数据
            for (int i = 1; i <= 10; i++) {
                // 1. 生成一条随机的模拟CAN帧
                String hexFrame = generateRandomCanFrame();

                // 2. 解析这条帧
                int flag = parseFlag(hexFrame);
                int speed = parseSpeed(hexFrame);

                // 3. 生成输出结果
                String result = "第" + i + "帧 | 标志位: " + flag + " | 车速: " + speed + " km/h";

                // 4. 打印到屏幕
                System.out.println(result);

                // 5. 保存到文件
                writer.println(result);

                Thread.sleep(500);
            }

            System.out.println("\n解析完成！结果已保存到文件: " + fileName);
        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * 生成一条随机的模拟CAN帧
     * 车速随机在 0-255 之间
     */
    private static String generateRandomCanFrame() {
        Random random = new Random();
        int speed = random.nextInt(256); // 随机车速

        // 标志位随机生成 0 - 7
        int flag = random.nextInt(8);

        // 构造第40字节: 高3位是标志位，低5位是车速的高5位
        int byte40 = (flag << 5) | ((speed >> 8) & 0x1F);
        int byte41 = speed & 0xFF;

        // 构造完整的64字节（128个16进制字符）的帧
        // 前78个字符（39个字节）全是0
        StringBuilder frameBuilder = new StringBuilder();
        for (int i = 0; i < 39; i++) {
            frameBuilder.append("00");
        }
        frameBuilder.append(String.format("%02X", byte40));
        frameBuilder.append(String.format("%02X", byte41));

        while (frameBuilder.length() < 128) {
            frameBuilder.append("00");
        }

        return frameBuilder.toString();
    }

    /**
     * 解析CAN帧中的标志位
     */
    private static int parseFlag(String hexFrame) {
        int byteIndex40 = 39*2; // 40字节的索引
        int byte40 = Integer.parseInt(hexFrame.substring(byteIndex40, byteIndex40 + 2), 16);
        return (byte40 >> 5) & 0x7;
    }

    /**
     * 解析CAN帧中的车速
     */
    private static int parseSpeed(String hexFrame) {
        int byteIndex40 = 39 * 2;
        int byteIndex41 = 40 * 2;
        int byte40 = Integer.parseInt(hexFrame.substring(byteIndex40, byteIndex40 + 2), 16);
        int byte41 = Integer.parseInt(hexFrame.substring(byteIndex41, byteIndex41 + 2), 16);



        return ((byte40 & 0x1F) << 8) | byte41;
    }
}
