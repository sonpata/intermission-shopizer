package com.salesmanager.core.business.modules.cms.tree;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Node of a {@link TreeCache}. Holds key/value data and can have child nodes.
 *
 * <p>Replacement for <code>org.infinispan.tree.Node</code> (see {@link TreeCache}).
 */
public class Node {

  private final TreeCache tree;
  private final Fqn fqn;

  Node(TreeCache tree, Fqn fqn) {
    this.tree = tree;
    this.fqn = fqn;
  }

  public Fqn getFqn() {
    return fqn;
  }

  /** Returns the child node for the given (relative to this node) Fqn, or null if it does not exist. */
  public Node getChild(Fqn relative) {
    Fqn child = resolve(relative);
    if (child.isRoot() || tree.cache().containsKey(TreeCache.nodeKey(child))) {
      return new Node(tree, child);
    }
    return null;
  }

  /** Creates the child node (and any missing ancestors) and returns it. */
  public Node addChild(Fqn relative) {
    Fqn child = resolve(relative);
    for (Fqn f = child; !f.isRoot(); f = f.getParent()) {
      tree.cache().putIfAbsent(TreeCache.nodeKey(f), Boolean.TRUE);
    }
    return new Node(tree, child);
  }

  /** Direct children of this node. */
  public Set<Node> getChildren() {
    Set<Node> children = new LinkedHashSet<>();
    String prefix = fqn.isRoot() ? Fqn.SEPARATOR : fqn + Fqn.SEPARATOR;
    for (String key : tree.cache().keySet()) {
      if (key.endsWith(TreeCache.NODE_MARKER) && key.startsWith(prefix)) {
        String path = key.substring(0, key.length() - TreeCache.NODE_MARKER.length());
        Fqn candidate = Fqn.fromString(path);
        if (candidate.size() == fqn.size() + 1) {
          children.add(new Node(tree, candidate));
        }
      }
    }
    return children;
  }

  public Set<String> getKeys() {
    Set<String> keys = new LinkedHashSet<>();
    String prefix = TreeCache.dataPrefix(fqn);
    for (String key : tree.cache().keySet()) {
      if (key.startsWith(prefix)) {
        keys.add(key.substring(prefix.length()));
      }
    }
    return keys;
  }

  public Object get(String key) {
    return tree.cache().get(TreeCache.dataPrefix(fqn) + key);
  }

  public Object put(String key, Object value) {
    return tree.cache().put(TreeCache.dataPrefix(fqn) + key, value);
  }

  public Object remove(String key) {
    return tree.cache().remove(TreeCache.dataPrefix(fqn) + key);
  }

  private Fqn resolve(Fqn relative) {
    if (fqn.isRoot()) {
      return relative;
    }
    return Fqn.fromString(fqn + relative.toString());
  }
}
