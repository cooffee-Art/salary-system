package com.salary.console.ui;

/**
 * 输入流结束标记。
 *
 * <p>Scanner 没有下一行时由 InputReader 抛出；Main 捕获后打印 goodbye 并正常退出，
 * 避免脚本输入耗尽或关闭终端后无限输出菜单。</p>
 */
public final class EndOfInputException extends RuntimeException { }
