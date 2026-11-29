package com.nexora.algorithm;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.NoSuchElementException;

public class MinHeap<T> {

    private static final int INITIAL_CAPACITY = 16;

    private final Comparator<? super T> comparator;
    private Object[] data;
    private int size;

    public MinHeap(Comparator<? super T> comparator) {
        if (comparator == null) {
            throw new IllegalArgumentException("Comparator must not be null");
        }
        this.comparator = comparator;
        this.data = new Object[INITIAL_CAPACITY];
    }

    public MinHeap(Comparator<? super T> comparator, Collection<? extends T> items) {
        this(comparator);
        if (items == null) {
            throw new IllegalArgumentException("Items must not be null");
        }
        ensureCapacity(items.size());
        for (T item : items) {
            if (item == null) {
                throw new IllegalArgumentException("Heap does not accept null items");
            }
            data[size++] = item;
        }
        for (int i = (size / 2) - 1; i >= 0; i--) {
            siftDown(i);
        }
    }

    public void insert(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Heap does not accept null items");
        }
        ensureCapacity(size + 1);
        data[size] = item;
        siftUp(size);
        size++;
    }

    public T extractMin() {
        if (size == 0) {
            throw new NoSuchElementException("Heap is empty");
        }
        T min = at(0);
        size--;
        data[0] = data[size];
        data[size] = null;
        if (size > 0) {
            siftDown(0);
        }
        return min;
    }

    public T peek() {
        if (size == 0) {
            throw new NoSuchElementException("Heap is empty");
        }
        return at(0);
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    private void siftUp(int index) {
        int child = index;
        while (child > 0) {
            int parent = (child - 1) / 2;
            if (comparator.compare(at(child), at(parent)) >= 0) {
                break;
            }
            swap(child, parent);
            child = parent;
        }
    }

    private void siftDown(int index) {
        int parent = index;
        while (true) {
            int left = 2 * parent + 1;
            int right = left + 1;
            int smallest = parent;
            if (left < size && comparator.compare(at(left), at(smallest)) < 0) {
                smallest = left;
            }
            if (right < size && comparator.compare(at(right), at(smallest)) < 0) {
                smallest = right;
            }
            if (smallest == parent) {
                break;
            }
            swap(parent, smallest);
            parent = smallest;
        }
    }

    private void swap(int i, int j) {
        Object temp = data[i];
        data[i] = data[j];
        data[j] = temp;
    }

    private void ensureCapacity(int required) {
        if (required > data.length) {
            data = Arrays.copyOf(data, Math.max(required, data.length * 2));
        }
    }

    @SuppressWarnings("unchecked")
    private T at(int index) {
        return (T) data[index];
    }
}
