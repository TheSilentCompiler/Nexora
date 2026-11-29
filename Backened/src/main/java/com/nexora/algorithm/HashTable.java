package com.nexora.algorithm;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class HashTable<K,V> {
    private static class Node<K,V> {
        K key;
        V value;
        Node<K,V> next;
        Node(K key, V value, Node<K,V> next) { this.key=key; this.value=value; this.next=next; }
    }
    private Node<K,V>[] buckets;
    private int size;
    @SuppressWarnings("unchecked")
    public HashTable() { buckets = (Node<K,V>[]) new Node[8]; }
    private int index(K key) { return (Objects.hashCode(key) & 0x7fffffff) % buckets.length; }
    public V get(K key) {
        for (Node<K,V> n=buckets[index(key)]; n!=null; n=n.next) if (Objects.equals(n.key,key)) return n.value;
        return null;
    }
    public V put(K key, V value) {
        int i=index(key);
        for (Node<K,V> n=buckets[i]; n!=null; n=n.next)
            if (Objects.equals(n.key,key)) { V old=n.value; n.value=value; return old; }
        buckets[i]=new Node<>(key,value,buckets[i]); size++;
        if (size > buckets.length*3/4) resize();
        return null;
    }
    public V remove(K key) {
        int i=index(key); Node<K,V> prev=null;
        for(Node<K,V> n=buckets[i];n!=null;prev=n,n=n.next) {
            if (Objects.equals(n.key,key)) {
                if(prev==null)buckets[i]=n.next;else prev.next=n.next;
                size--;return n.value;
            }
        }
        return null;
    }
    @SuppressWarnings("unchecked")
    private void resize() {
        Node<K,V>[] old=buckets; buckets=(Node<K,V>[])new Node[old.length*2];
        for (Node<K,V> head:old) for(Node<K,V> n=head;n!=null;) {
            Node<K,V> next=n.next;
            int i=index(n.key);n.next=buckets[i];buckets[i]=n;n=next;
        }
    }
    public int size() { return size; }
    public Map<K,V> snapshot() {
        Map<K,V> view=new LinkedHashMap<>();
        for (Node<K,V> head:buckets) for(Node<K,V> n=head;n!=null;n=n.next) view.put(n.key,n.value);
        return view;
    }
}
