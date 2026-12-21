package com.salary.console.ui;

import com.salary.console.i18n.I18n;

import java.util.Scanner;

/**
 * 控制台输入封装。
 *
 * <p>统一处理：提示语输出、UTF-8 行读取、数字解析和非法输入重试。
 * 输入耗尽时抛出 EndOfInputException，由 Main 统一按正常退出处理。</p>
 */
public final class InputReader {

    private final Scanner scanner;

    /** 构造时注入主程序的 Scanner，避免多个菜单争抢标准输入。 */
    public InputReader(Scanner scanner) {
        this.scanner = scanner;
    }

    /** 打印语言包提示并读取一行；去除 UTF-8 BOM 和首尾空白。 */
    public String readLine(String promptKey) {
        System.out.print(I18n.get(promptKey));
        if (!scanner.hasNextLine()) {
            throw new EndOfInputException();
        }
        String line = scanner.nextLine();
        // 兼容从文件/管道重定向时出现的 UTF-8 BOM
        if (line.startsWith("\uFEFF")) {
            line = line.substring(1);
        }
        return line.trim();
    }

    /**
     * 读取 [min, max] 范围内的整数，非法输入会重新提示。
     * 非数字提示 common.invalidNumber，越界提示 common.invalidChoice。
     */
    public int readInt(String promptKey, int min, int max) {
        while (true) {
            String line = readLine(promptKey);
            try {
                int value = Integer.parseInt(line);
                if (value < min || value > max) {
                    System.out.println(I18n.get("common.invalidChoice", min, max));
                    continue;
                }
                return value;
            } catch (NumberFormatException exception) {
                System.out.println(I18n.get("common.invalidNumber"));
            }
        }
    }

    /** 等待用户按回车，主要用于未来需要分页/确认的界面。 */
    public void waitForEnter() {
        System.out.print(I18n.get("common.pressEnter"));
        if (scanner.hasNextLine()) {
            scanner.nextLine();
        }
    }

    /** 关闭底层 Scanner；Main 使用 try-with-resources，通常无需显式调用。 */
    public void close() {
        scanner.close();
    }
}
