package com.salary.console.ui;

import com.salary.console.i18n.I18n;

import java.util.List;

/**
 * 通用控制台菜单：渲染标题、编号选项和退出项。
 *
 * <p>用法：{@code MenuItem selected = new Menu("menu.main", items, input).select();}
 * 返回 null 表示用户选择 0（退出当前菜单）；编号从 1 开始，对应 items 下标 +1。
 * 菜单标题和选项文案都从 I18n 读取，保证每次切换语言后渲染最新语言。</p>
 */
public final class Menu {

    /** 当前菜单标题的 i18n key。 */
    private final String titleKey;
    /** 菜单项列表，顺序决定显示编号。 */
    private final List<MenuItem> items;
    /** 统一输入封装。 */
    private final InputReader input;

    /** 创建菜单对象；菜单只在 select() 时读取输入，不会在构造时阻塞。 */
    public Menu(String titleKey, List<MenuItem> items, InputReader input) {
        this.titleKey = titleKey;
        this.items = items;
        this.input = input;
    }

    /**
     * 渲染菜单并等待用户选择。
     *
     * @return 选中的 MenuItem；输入 0 时返回 null
     */
    public MenuItem select() {
        System.out.println();
        System.out.println("=".repeat(64));
        System.out.println(I18n.get("app.title"));
        System.out.println(I18n.get(titleKey));
        System.out.println("=".repeat(64));

        for (int index = 0; index < items.size(); index++) {
            System.out.printf(" %d. %s%n", index + 1, I18n.get(items.get(index).labelKey()));
        }
        System.out.printf(" 0. %s%n", I18n.get("common.exit"));

        int choice = input.readInt("common.select", 0, items.size());
        if (choice == 0) {
            return null;
        }
        return items.get(choice - 1);
    }
}
