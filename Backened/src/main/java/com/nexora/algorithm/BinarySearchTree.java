package com.nexora.algorithm;

import java.util.ArrayList;
import java.util.List;

public class BinarySearchTree {
    private static class Node { int value; Node left,right; Node(int value){this.value=value;} }
    private Node root;
    public void insert(int value) { root=insert(root,value); }
    private Node insert(Node n,int v) {
        if(n==null)return new Node(v);
        if(v<n.value)n.left=insert(n.left,v); else if(v>n.value)n.right=insert(n.right,v);
        return n;
    }
    public boolean contains(int value) {
        Node n=root;
        while(n!=null) { if(value==n.value)return true;n=value<n.value?n.left:n.right; }
        return false;
    }
    public void delete(int value) { root=delete(root,value); }
    private Node delete(Node n,int value) {
        if(n==null)return null;
        if(value<n.value)n.left=delete(n.left,value);
        else if(value>n.value)n.right=delete(n.right,value);
        else {
            if(n.left==null)return n.right;
            if(n.right==null)return n.left;
            Node next=n.right;while(next.left!=null)next=next.left;
            n.value=next.value;n.right=delete(n.right,next.value);
        }
        return n;
    }
    public List<Integer> inorder() { List<Integer> result=new ArrayList<>();traverse(root,result);return result; }
    private void traverse(Node n,List<Integer> out) { if(n==null)return;traverse(n.left,out);out.add(n.value);traverse(n.right,out); }
}
