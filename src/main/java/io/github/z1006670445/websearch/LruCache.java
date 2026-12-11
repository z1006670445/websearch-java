package io.github.z1006670445.websearch;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 最简 LRU 缓存（访问序 + 容量上限），线程安全。
 *
 * <p>用途：低频场景下同一个 query 会被反复调（改一版代码重跑一次），
 * 缓存能把这部分重复调用全挡掉，白嫖党的额度就是这么省出来的。
 */
public final class LruCache<K, V> {

    private final Map<K, V> map;

    public LruCache(final int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        this.map = new LinkedHashMap<K, V>(16, 0.75f, true) {
            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }

    public synchronized V get(K key) {
        return map.get(key);
    }

    public synchronized void put(K key, V value) {
        if (key == null || value == null) {
            return;
        }
        map.put(key, value);
    }

    public synchronized boolean contains(K key) {
        return map.containsKey(key);
    }

    public synchronized int size() {
        return map.size();
    }

    public synchronized void clear() {
        map.clear();
    }
}
