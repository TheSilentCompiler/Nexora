package com.nexora.algorithm;

import java.util.*;
import java.util.function.Consumer;

public class Graph {
    private final Map<Integer,List<Integer>> adjacency=new LinkedHashMap<>();
    private final boolean directed;
    public Graph(boolean directed){this.directed=directed;}
    public void addNode(int node){adjacency.computeIfAbsent(node,k->new ArrayList<>());}
    public void addEdge(int from,int to){
        addNode(from);addNode(to);
        if(!adjacency.get(from).contains(to))adjacency.get(from).add(to);
        if(!directed&&!adjacency.get(to).contains(from))adjacency.get(to).add(from);
    }
    public int nodes(){return adjacency.size();}
    public List<Integer> bfs(int start,Consumer<Integer> step){
        addNode(start);Set<Integer> seen=new HashSet<>();List<Integer> visit=new ArrayList<>();
        CustomQueue<Integer> queue=new CustomQueue<>();queue.enqueue(start);seen.add(start);
        while(!queue.isEmpty()){
            int node=queue.dequeue();visit.add(node);step.accept(node);
            for(int neighbor:adjacency.get(node))if(seen.add(neighbor))queue.enqueue(neighbor);
        }
        return visit;
    }
    public List<Integer> dfs(int start,Consumer<Integer> step){
        addNode(start);Set<Integer> seen=new HashSet<>();List<Integer> visit=new ArrayList<>();
        CustomStack<Integer> stack=new CustomStack<>();stack.push(start);
        while(!stack.isEmpty()){
            int node=stack.pop();if(!seen.add(node))continue;
            visit.add(node);step.accept(node);
            List<Integer> neighbors=adjacency.get(node);
            for(int i=neighbors.size()-1;i>=0;i--)if(!seen.contains(neighbors.get(i)))stack.push(neighbors.get(i));
        }
        return visit;
    }
}
