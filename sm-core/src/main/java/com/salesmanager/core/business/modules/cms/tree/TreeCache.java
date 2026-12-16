package com.salesmanager.core.business.modules.cms.tree;

import java.util.Objects;

import org.infinispan.Cache;

/**
 * Minimal hierarchical (tree) view on top of a flat Infinispan {@link Cache}.
 *
 * <p>Replacement for <code>org.infinispan.tree.TreeCache</code>, which no longer exists in
 * Infinispan 14+. Only the operations used by the CMS file managers are supported.
 *
 * <p>Storage layout inside the flat cache (all keys are Strings):
 * <ul>
 * <li><code>&lt;fqn&gt; + NODE_MARKER</code> &rarr; <code>Boolean.TRUE</code>: the node exists</li>
 * <li><code>&lt;fqn&gt; + DATA_MARKER + &lt;key&gt;</code> &rarr; value: data entry of the node</li>
 * </ul>
 */
public class TreeCache {

  static final String NODE_MARKER = "\u0000";
  static final String DATA_MARKER = "\u0001";

  private final Cache<String, Object> cache;
  private final Node root;

  public TreeCache(Cache<String, Object> cache) {
    this.cache = Objects.requireNonNull(cache, "cache");
    this.root = new Node(this, Fqn.ROOT);
  }

  public Node getRoot() {
    return root;
  }

  Cache<String, Object> cache() {
    return cache;
  }

  static String nodeKey(Fqn fqn) {
    return fqn + NODE_MARKER;
  }

  static String dataPrefix(Fqn fqn) {
    return fqn + DATA_MARKER;
  }
}
