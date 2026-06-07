/**
 * 模拟CAN车速数据解析
 * 这是first print
 */
public class first {

    public static void main(String[] args) {

        // 1. 模拟一条来自CAN总线的十六进制数据帧
        //    假设第40、41字节是车速，第40字节高3位是标志位，低5位+第41字节是速度值
        //    这是一条模拟的、16进制字符串，长度128个字符，代表64个字节


        String hexFrame = "000000000000000000000000000000000000000000000000000000000000000000000000000000A07F0000000000000000000000000000000000000000000000";

        System.out.println("hexFrame: " + hexFrame.length());
        // 2. 提取我们需要的第40和第41个字节（索引从0开始，所以是第39、40个字节）
        int byteIndex40 = 39 * 2; // 第40字节的起始字符索引
        int byteIndex41 = 40 * 2; // 第41字节的起始字符索引

        // 3. 从16进制字符串中，截取并解析出这两个字节的整数值
        int byte40 = Integer.parseInt(hexFrame.substring(byteIndex40, byteIndex40 + 2), 16);
        int byte41 = Integer.parseInt(hexFrame.substring(byteIndex41, byteIndex41 + 2), 16);

        System.out.println("byte40: " + byte40);
        System.out.println("byte41: " + byte41);

        // 4. 【核心】用位运算提取标志位和车速
        int flag = (byte40 >> 5) & 0x07;  // 取byte40的高3位
        int speed = ((byte40 & 0x1F) << 8) | byte41; // 取byte40的低5位，加上byte41的8位，组成13位车速

        // 5. 打印结果
        System.out.println("模拟CAN数据解析成功！");
        System.out.println("标志位: " + flag);
        System.out.println("车速: " + speed + " km/h");
    }
}