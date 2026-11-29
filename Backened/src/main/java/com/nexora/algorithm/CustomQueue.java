package com.nexora.algorithm;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

public class CustomQueue<T> {
    private static class Node<T> {
        T value;
        Node<T> next;
        Node(T value) { this.value = value; }
    }
    private Node<T> first, last;
    private int size;
    public void enqueue(T value) {
        Node<T> node = new Node<>(value);
        if (last == null) first = node;
        else last.next = node;
        last = node;
        size++;
    }
    public T peek() { if (first == null) throw new NoSuchElementException("Queue is empty"); return first.value; }
    public T dequeue() {
        T value = peek();
        first = first.next;
        if (first == null) last = null;
        size--;
        return value;
    }
    public boolean isEmpty() { return first == null; }
    public int size() { return size; }
    public List<T> snapshot() {
        List<T> values = new ArrayList<>();
        for (Node<T> n = first; n != null; n = n.next) values.add(n.value);
        return values;
    }
}
