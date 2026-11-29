package com.nexora.controller;

import com.nexora.algorithm.*;
import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/dsa")
public class DsaController {
    public record Operation(String op, Integer value, Integer key) {}
    public record RunInput(String algorithm, List<Operation> operations, List<Integer> array,
                           Integer target, Boolean directed, List<List<Integer>> edges, Integer start) {}

    private static final List<String> KEYS = List.of(
        "STACK", "QUEUE", "LINKED_LIST", "MIN_HEAP", "HASH_TABLE", "BST", "AVL_TREE",
        "BFS", "DFS", "MERGE_SORT", "QUICK_SORT", "BINARY_SEARCH", "LINEAR_SEARCH", "FACTORIAL_RECURSION");

    private String complexity(String key) {
        return switch (key) {
            case "STACK", "QUEUE" -> "O(1) per operation";
            case "LINKED_LIST" -> "O(1) at ends; O(n) search/delete by value";
            case "MIN_HEAP" -> "O(log n) insert/extract; O(1) peek";
            case "HASH_TABLE" -> "O(1) average, O(n) worst";
            case "BST" -> "O(log n) average, O(n) worst";
            case "AVL_TREE" -> "O(log n) insert/search/delete";
            case "BFS", "DFS" -> "O(V + E)";
            case "MERGE_SORT" -> "O(n log n)";
            case "QUICK_SORT" -> "O(n log n) average; O(n²) worst";
            case "BINARY_SEARCH" -> "O(log n)";
            case "LINEAR_SEARCH" -> "O(n)";
            default -> "O(n)";
        };
    }
    private String space(String key) {
        return switch (key) {
            case "BINARY_SEARCH", "LINEAR_SEARCH" -> "O(1)";
            case "QUICK_SORT" -> "O(log n) average recursion stack, O(n) worst";
            case "BFS", "DFS" -> "O(V) traversal state, O(V + E) adjacency storage";
            case "MERGE_SORT" -> "O(n)";
            default -> "O(n)";
        };
    }
    @GetMapping("/algorithms")
    public ApiResponse<?> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (String key : KEYS) {
            String category = switch (key) {
                case "BFS", "DFS" -> "GRAPH";
                case "MERGE_SORT", "QUICK_SORT" -> "SORTING";
                case "BINARY_SEARCH", "LINEAR_SEARCH" -> "SEARCH";
                case "FACTORIAL_RECURSION" -> "RECURSION";
                default -> "DATA STRUCTURE";
            };
            boolean real = "MIN_HEAP".equals(key);
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("key", key);
            info.put("name", key.replace('_', ' '));
            info.put("category", category);
            info.put("usedInFeature", real ? "Assignment and personal-task scheduler" : "DSA showcase");
            info.put("implementation", "CUSTOM");
            info.put("timeComplexity", complexity(key));
            info.put("spaceComplexity", space(key));
            info.put("description", real ? "Custom MinHeap used in the real scheduler" : "Step-by-step custom algorithm demonstration");
            result.add(info);
        }
        return ApiResponse.ok("Algorithms", result);
    }
    private static void step(List<Map<String, Object>> steps, String message, Object state) {
        steps.add(Map.of("stepNumber", steps.size() + 1, "description", message, "state", state));
    }
    private static int required(Integer value, String name) {
        if (value == null) throw FeatureSupport.bad(name + " is required");
        return value;
    }
    private static String op(Operation operation) {
        if (operation == null || operation.op() == null) throw FeatureSupport.bad("Operation name is required");
        return operation.op().toUpperCase(Locale.ROOT);
    }
    private static void mergeSort(List<Integer> a, int lo, int hi, List<Map<String, Object>> steps) {
        if (hi - lo < 2) return;
        int mid = (lo + hi) / 2;
        mergeSort(a, lo, mid, steps);
        mergeSort(a, mid, hi, steps);
        List<Integer> temp = new ArrayList<>();
        int i = lo, j = mid;
        while (i < mid && j < hi) temp.add(a.get(i) <= a.get(j) ? a.get(i++) : a.get(j++));
        while (i < mid) temp.add(a.get(i++));
        while (j < hi) temp.add(a.get(j++));
        for (int k = 0; k < temp.size(); k++) a.set(lo + k, temp.get(k));
        step(steps, "Merged range " + lo + " to " + (hi - 1), new ArrayList<>(a));
    }
    private static void quickSort(List<Integer> a, int lo, int hi, List<Map<String, Object>> steps) {
        if (lo >= hi) return;
        int pivot = a.get(hi), i = lo;
        for (int j = lo; j < hi; j++) {
            if (a.get(j) <= pivot) {
                Collections.swap(a, i++, j);
                step(steps, "Moved item before pivot " + pivot, new ArrayList<>(a));
            }
        }
        Collections.swap(a, i, hi);
        step(steps, "Pivot " + pivot + " placed at index " + i, new ArrayList<>(a));
        quickSort(a, lo, i - 1, steps);
        quickSort(a, i + 1, hi, steps);
    }
    private static long factorial(int n, List<Map<String, Object>> steps) {
        if (n <= 1) {
            step(steps, "Base case factorial(" + n + ")", 1);
            return 1;
        }
        long value = n * factorial(n - 1, steps);
        step(steps, "Return factorial(" + n + ")", value);
        return value;
    }

    @PostMapping("/run")
    public ApiResponse<?> run(@RequestBody RunInput input) {
        if (input == null || input.algorithm() == null || !KEYS.contains(input.algorithm()))
            throw FeatureSupport.bad("Unknown algorithm");
        String algorithm = input.algorithm();
        List<Integer> array = input.array() == null ? new ArrayList<>() : new ArrayList<>(input.array());
        List<Operation> ops = input.operations() == null ? List.of() : input.operations();
        if (array.size() > 50 || ops.size() > 100 || array.contains(null))
            throw FeatureSupport.bad("Up to 50 non-null numbers and 100 operations are allowed");
        List<Map<String, Object>> steps = new ArrayList<>();
        Object result;
        switch (algorithm) {
            case "MIN_HEAP" -> {
                MinHeap<Integer> heap = new MinHeap<>(Integer::compare);
                List<Integer> removed = new ArrayList<>();
                if (ops.isEmpty()) {
                    for (int value : array) {
                        heap.insert(value);
                        step(steps, "Insert " + value, Map.of("size", heap.size(), "min", heap.peek()));
                    }
                } else for (Operation operation : ops) {
                    switch (op(operation)) {
                        case "INSERT" -> {
                            int value = required(operation.value(), "value");
                            heap.insert(value);
                            step(steps, "Insert " + value, Map.of("size", heap.size(), "min", heap.peek()));
                        }
                        case "EXTRACT_MIN" -> {
                            if (heap.isEmpty()) step(steps, "Heap empty", List.of());
                            else {
                                int value = heap.extractMin();
                                removed.add(value);
                                step(steps, "Extract minimum " + value, Map.of("size", heap.size()));
                            }
                        }
                        case "PEEK" -> step(steps, "Peek", heap.isEmpty() ? "Heap empty" : heap.peek());
                        default -> throw FeatureSupport.bad("Unsupported heap operation");
                    }
                }
                List<Integer> remaining = new ArrayList<>();
                while (!heap.isEmpty()) remaining.add(heap.extractMin());
                result = Map.of("extracted", removed, "remainingSorted", remaining);
            }
            case "STACK" -> {
                CustomStack<Integer> stack = new CustomStack<>();
                List<Integer> removed = new ArrayList<>();
                if (ops.isEmpty()) for (int value : array) {
                    stack.push(value); step(steps, "Push " + value, stack.snapshot());
                }
                else for (Operation operation : ops) {
                    switch (op(operation)) {
                        case "PUSH" -> { int value = required(operation.value(), "value");stack.push(value);step(steps,"Push "+value,stack.snapshot()); }
                        case "POP" -> { if (!stack.isEmpty()) removed.add(stack.pop());step(steps,"Pop",stack.snapshot()); }
                        case "PEEK" -> step(steps,"Peek",stack.isEmpty()?"Stack empty":stack.peek());
                        default -> throw FeatureSupport.bad("Unsupported stack operation");
                    }
                }
                result = Map.of("remainingTopFirst", stack.snapshot(), "removed", removed);
            }
            case "QUEUE" -> {
                CustomQueue<Integer> queue = new CustomQueue<>();
                List<Integer> removed = new ArrayList<>();
                if (ops.isEmpty()) for (int value : array) {
                    queue.enqueue(value);step(steps,"Enqueue "+value,queue.snapshot());
                }
                else for (Operation operation : ops) {
                    switch (op(operation)) {
                        case "ENQUEUE" -> { int value=required(operation.value(),"value");queue.enqueue(value);step(steps,"Enqueue "+value,queue.snapshot()); }
                        case "DEQUEUE" -> { if(!queue.isEmpty())removed.add(queue.dequeue());step(steps,"Dequeue",queue.snapshot()); }
                        case "PEEK" -> step(steps,"Peek",queue.isEmpty()?"Queue empty":queue.peek());
                        default -> throw FeatureSupport.bad("Unsupported queue operation");
                    }
                }
                result=Map.of("remainingFrontFirst",queue.snapshot(),"removed",removed);
            }
            case "LINKED_LIST" -> {
                DoublyLinkedList<Integer> list = new DoublyLinkedList<>();
                if (ops.isEmpty()) for (int value:array) {list.addLast(value);step(steps,"Insert tail "+value,list.snapshot());}
                else for (Operation operation:ops) {
                    switch(op(operation)) {
                        case "INSERT" -> {int value=required(operation.value(),"value");list.addLast(value);step(steps,"Insert tail "+value,list.snapshot());}
                        case "PUSH" -> {int value=required(operation.value(),"value");list.addFirst(value);step(steps,"Insert head "+value,list.snapshot());}
                        case "DELETE" -> {int value=required(operation.value(),"value");boolean removed=list.delete(value);step(steps,"Delete "+value+": "+removed,list.snapshot());}
                        case "SEARCH" -> {int value=required(operation.value(),"value");step(steps,"Search "+value,list.contains(value));}
                        default -> throw FeatureSupport.bad("Unsupported linked list operation");
                    }
                }
                result=list.snapshot();
            }
            case "HASH_TABLE" -> {
                HashTable<Integer,Integer> table=new HashTable<>();
                if(ops.isEmpty())for(int value:array){table.put(value,value);step(steps,"Put "+value,table.snapshot());}
                else for(Operation operation:ops) {
                    int key=required(operation.key()!=null?operation.key():operation.value(),"key");
                    switch(op(operation)) {
                        case "PUT" -> {int value=required(operation.value(),"value");table.put(key,value);step(steps,"Put "+key+" = "+value,table.snapshot());}
                        case "GET" -> step(steps,"Get "+key,table.get(key)==null?"Not found":table.get(key));
                        case "REMOVE" -> {table.remove(key);step(steps,"Remove "+key,table.snapshot());}
                        default -> throw FeatureSupport.bad("Unsupported hash table operation");
                    }
                }
                result=table.snapshot();
            }
            case "BST", "AVL_TREE" -> {
                BinarySearchTree bst=algorithm.equals("BST")?new BinarySearchTree():null;
                AvlTree avl=algorithm.equals("AVL_TREE")?new AvlTree():null;
                if(ops.isEmpty())for(int value:array) {
                    if(bst!=null)bst.insert(value);else avl.insert(value);
                    step(steps,"Insert "+value,bst!=null?bst.inorder():avl.inorder());
                } else for(Operation operation:ops) {
                    int value=required(operation.value(),"value");String command=op(operation);
                    switch(command) {
                        case "INSERT" -> {if(bst!=null)bst.insert(value);else avl.insert(value);}
                        case "DELETE" -> {if(bst!=null)bst.delete(value);else avl.delete(value);}
                        case "SEARCH" -> {boolean found=bst!=null?bst.contains(value):avl.contains(value);step(steps,"Search "+value,found);continue;}
                        default -> throw FeatureSupport.bad("Unsupported tree operation");
                    }
                    step(steps,command+" "+value,bst!=null?bst.inorder():avl.inorder());
                }
                result=bst!=null?Map.of("inorder",bst.inorder()):Map.of("inorder",avl.inorder(),"height",avl.height(),"rotations",avl.rotations());
            }
            case "BFS", "DFS" -> {
                List<List<Integer>> edges=input.edges()==null?List.of():input.edges();
                if(edges.size()>50)throw FeatureSupport.bad("Up to 50 edges are allowed");
                Graph graph=new Graph(Boolean.TRUE.equals(input.directed()));
                for(List<Integer> edge:edges) {
                    if(edge==null||edge.size()!=2||edge.get(0)==null||edge.get(1)==null)throw FeatureSupport.bad("Every edge must contain 2 integer nodes");
                    graph.addEdge(edge.get(0),edge.get(1));
                }
                if(graph.nodes()>30)throw FeatureSupport.bad("Up to 30 graph nodes are allowed");
                int start=input.start()==null?1:input.start();
                List<Integer> visited=new ArrayList<>();
                result=algorithm.equals("BFS")
                    ? graph.bfs(start,node->{visited.add(node);step(steps,"Visit "+node,new ArrayList<>(visited));})
                    : graph.dfs(start,node->{visited.add(node);step(steps,"Visit "+node,new ArrayList<>(visited));});
                if(graph.nodes()>30)throw FeatureSupport.bad("Up to 30 graph nodes are allowed");
            }
            case "MERGE_SORT", "QUICK_SORT" -> {
                if(algorithm.equals("MERGE_SORT"))mergeSort(array,0,array.size(),steps);
                else quickSort(array,0,array.size()-1,steps);
                result=array;
            }
            case "BINARY_SEARCH", "LINEAR_SEARCH" -> {
                int target=required(input.target(),"target");int found=-1;
                if(algorithm.equals("BINARY_SEARCH")){
                    for(int i=1;i<array.size();i++)if(array.get(i-1)>array.get(i))
                        throw FeatureSupport.bad("Binary search requires a sorted array");
                    int lo=0,hi=array.size()-1;
                    while(lo<=hi){int mid=(lo+hi)/2;step(steps,"Check midpoint index "+mid,array.get(mid));
                        if(array.get(mid)==target){found=mid;break;}
                        if(array.get(mid)<target)lo=mid+1;else hi=mid-1;
                    }
                }else for(int i=0;i<array.size();i++){
                    step(steps,"Check index "+i,array.get(i));
                    if(array.get(i)==target){found=i;break;}
                }
                result=Map.of("index",found);
            }
            case "FACTORIAL_RECURSION" -> {
                int n=input.target()==null?5:input.target();
                if(n<0||n>20)throw FeatureSupport.bad("Factorial target must be between 0 and 20");
                result=factorial(n,steps);
            }
            default -> throw FeatureSupport.bad("Unknown algorithm");
        }
        Map<String,Object> answer=new LinkedHashMap<>();
        answer.put("algorithm",algorithm);
        answer.put("steps",steps);
        answer.put("result",result);
        answer.put("timeComplexity",complexity(algorithm));
        answer.put("spaceComplexity",space(algorithm));
        return ApiResponse.ok("Algorithm completed",answer);
    }
}
