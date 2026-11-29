package com.nexora.algorithm;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

public class CustomStack<T> {
    private static class Node<T> {
        T value;
        Node<T> next;
        Node(T value, Node<T> next) { this.value = value; this.next = next; }
    }
    private Node<T> top;
    private int size;
    public void push(T value) { top = new Node<>(value, top); size++; }
    public T peek() { if (top == null) throw new NoSuchElementException("Stack is empty"); return top.value; }
    public T pop() { T value = peek(); top = top.next; size--; return value; }
    public boolean isEmpty() { return top == null; }
    public int size() { return size; }
    public List<T> snapshot() {
        List<T> values = new ArrayList<>();
        for (Node<T> n = top; n != null; n = n.next) values.add(n.value);
        return values; // Top first
    }
}
