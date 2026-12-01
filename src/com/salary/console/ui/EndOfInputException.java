package com.salary.console.ui;

/** 输入流结束时离开主循环，避免脚本/关闭终端后不断输出菜单。 */
public final class EndOfInputException extends RuntimeException { }
