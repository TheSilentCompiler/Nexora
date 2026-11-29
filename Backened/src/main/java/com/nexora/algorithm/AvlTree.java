package com.nexora.algorithm;

import java.util.ArrayList;
import java.util.List;

public class AvlTree {
    private static class Node {
        int value,height=1;
        Node left,right;
        Node(int value){this.value=value;}
    }
    private Node root;
    private int rotations;
    private int height(Node n) { return n==null?0:n.height; }
    private void update(Node n) { n.height=1+Math.max(height(n.left),height(n.right)); }
    private int balance(Node n) { return n==null?0:height(n.left)-height(n.right); }
    private Node right(Node y) {
        Node x=y.left; Node middle=x.right;
        x.right=y;y.left=middle;update(y);update(x);rotations++;return x;
    }
    private Node left(Node x) {
        Node y=x.right;Node middle=y.left;
        y.left=x;x.right=middle;update(x);update(y);rotations++;return y;
    }
    private Node rebalance(Node n) {
        update(n);
        if(balance(n)>1) { if(balance(n.left)<0)n.left=left(n.left);return right(n); }
        if(balance(n)<-1) { if(balance(n.right)>0)n.right=right(n.right);return left(n); }
        return n;
    }
    public void insert(int value) { root=insert(root,value); }
    private Node insert(Node n,int v) {
        if(n==null)return new Node(v);
        if(v<n.value)n.left=insert(n.left,v);
        else if(v>n.value)n.right=insert(n.right,v);
        else return n;
        return rebalance(n);
    }
    public boolean contains(int value) {
        Node n=root;while(n!=null){if(value==n.value)return true;n=value<n.value?n.left:n.right;}return false;
    }
    public void delete(int value){root=delete(root,value);}
    private Node delete(Node n,int v) {
        if(n==null)return null;
        if(v<n.value)n.left=delete(n.left,v);
        else if(v>n.value)n.right=delete(n.right,v);
        else {
            if(n.left==null)return n.right;
            if(n.right==null)return n.left;
            Node successor=n.right;while(successor.left!=null)successor=successor.left;
            n.value=successor.value;n.right=delete(n.right,successor.value);
        }
        return rebalance(n);
    }
    public int height(){return height(root);}
    public int rotations(){return rotations;}
    public List<Integer> inorder(){List<Integer> result=new ArrayList<>();traverse(root,result);return result;}
    private void traverse(Node n,List<Integer> out){if(n==null)return;traverse(n.left,out);out.add(n.value);traverse(n.right,out);}
}
