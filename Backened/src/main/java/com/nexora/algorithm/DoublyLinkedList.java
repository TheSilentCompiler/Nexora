package com.nexora.algorithm;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

public class DoublyLinkedList<T> {
    private static class Node<T> {
        T value;
        Node<T> prev, next;
        Node(T value) { this.value = value; }
    }
    private Node<T> first, last;
    private int size;
    public void addFirst(T value) {
        Node<T> n = new Node<>(value);
        n.next = first;
        if (first == null) last = n; else first.prev = n;
        first = n; size++;
    }
    public void addLast(T value) {
        Node<T> n = new Node<>(value);
        n.prev = last;
        if (last == null) first = n; else last.next = n;
        last = n; size++;
    }
    private T unlink(Node<T> n) {
        if (n.prev == null) first = n.next; else n.prev.next = n.next;
        if (n.next == null) last = n.prev; else n.next.prev = n.prev;
        size--; return n.value;
    }
    public T removeFirst() { if (first == null) throw new NoSuchElementException("List is empty"); return unlink(first); }
    public T removeLast() { if (last == null) throw new NoSuchElementException("List is empty"); return unlink(last); }
    public boolean delete(T value) {
        for (Node<T> n=first; n!=null; n=n.next) if (Objects.equals(value, n.value)) { unlink(n); return true; }
        return false;
    }
    public boolean contains(T value) {
        for (Node<T> n=first; n!=null; n=n.next) if (Objects.equals(value, n.value)) return true;
        return false;
    }
    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
    public List<T> snapshot() {
        List<T> values=new ArrayList<>();
        for (Node<T> n=first; n!=null; n=n.next) values.add(n.value);
        return values;
    }
}
