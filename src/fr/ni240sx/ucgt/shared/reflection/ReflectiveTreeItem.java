package fr.ni240sx.ucgt.shared.reflection;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.List;

import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.GTFieldsReflect;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.GTListReflect;
import javafx.collections.ObservableList;
import javafx.scene.control.TreeItem;

public class ReflectiveTreeItem extends TreeItem<PropertyEntryBase>{
	
	public ReflectiveTreeItem(PropertyEntryBase itm) {
		super(itm);
//		this.expandedProperty().addListener((obs, was, is) -> {
//			if (is) {
//				for (var c : this.getChildren()) {
//					((ReflectiveTreeItem)c).invalidated = true;
//				}
//			}
//		});
	}
	
	boolean leafInit = false;
	boolean leaf = false;
//	boolean invalidated = true;
	
	@Override
	public boolean isLeaf() {
		if (leafInit) return leaf;
		
		if (this.getValue() == null || this.getValue().o == null) return true;
		var o = this.getValue().o;

		if (o.getClass() == Boolean.class || o.getClass() == Integer.class || o.getClass() == Short.class || o.getClass() == Byte.class || o.getClass() == Float.class || o.getClass() == String.class) {
			leaf = true;
		} else if (Object[].class.isAssignableFrom(o.getClass())) {
			var l = (Object[])o;
			leaf = l.length == 0;
		} else if (List.class.isAssignableFrom(o.getClass())) {
			var l = (List<?>)o;
			leaf = l.size() == 0;
		} else {
			try {
				var beanInfo = Introspector.getBeanInfo(o.getClass());
				for (PropertyDescriptor pd : beanInfo.getPropertyDescriptors()) {
					if (
							!"class".equals(pd.getName()) 
							&& !"declaringClass".equals(pd.getName())
							//&& !"empty".equals(pd.getName())
							//&& !"blank".equals(pd.getName())
							) {
						leaf = false;
						break;
					}
				}
			} catch (IntrospectionException ex) {ex.printStackTrace();}
		}
		
		leafInit = true;
		return leaf;
	}
	
	@Override
	public ObservableList<TreeItem<PropertyEntryBase>> getChildren() {
//		ObservableList<TreeItem<PropertyEntryBase>> children = FXCollections.observableArrayList();
		var children = super.getChildren();
		
		//doesn worj
		//(this.getParent() != null && !this.getParent().isExpanded())
		
		if (this.getValue() == null || this.getValue().o == null || (this.getParent() != null && !this.getParent().isExpanded())) return children;
		if (children.size() != 0) return children; //TODO invalidation in all that ?
		
		var o = this.getValue().o;
		
		if (o.getClass() == Boolean.class || o.getClass() == Integer.class || o.getClass() == Short.class || o.getClass() == Byte.class || o.getClass() == Float.class || o.getClass() == String.class) {
			//prevent showing subproperties for these, because there's some!
		} else if (Float.TYPE.equals(o.getClass().getComponentType())) {
			for (int i=0; i<((float[])o).length; i++) {
				var child = new ReflectiveTreeItem(new PropertyEntry(this, ((float[])o)[i], "["+i+"]"));
		    	children.add(child);
			}
		} else if (Integer.TYPE.equals(o.getClass().getComponentType())) {
			for (int i=0; i<((int[])o).length; i++) {
				var child = new ReflectiveTreeItem(new PropertyEntry(this, ((int[])o)[i], "["+i+"]"));
		    	children.add(child);
			}
		} else if (Object[].class.isAssignableFrom(o.getClass())) {
			var l = (Object[])o;
			
			for (int i=0; i<l.length; i++) {
				try {
				    	var child = new ReflectiveTreeItem(new PropertyEntry(this, l[i], "["+i+"]"));
				    	children.add(child);
					} catch (Exception ex) {
						ex.printStackTrace();
					}
			}
		} else if (List.class.isAssignableFrom(o.getClass())) {
			var l = (List<?>)o;
			for (int i=0; i<l.size(); i++) {
				try {
//			    	var child = new TreeItem<String>(c.toString());
			    	ReflectiveTreeItem child;
					if (GTListReflect.class.isAssignableFrom(o.getClass())) {
						child = new ReflectiveTreeItem(new ListPropertyEntry(this, l, i,((GTListReflect)o).getFormatter(), ((GTListReflect)o).getParser(), ((GTListReflect)o).getNode()));
					} else {
						child = new ReflectiveTreeItem(new ListPropertyEntry(this, l, i));
					}
//						child.getValue().value.textProperty().addListener(new WeakInvalidationListener((obs) -> {
//							this.getChildren().clear(); //make ready for list resize
//						}));
			    	children.add(child);
				} catch (Exception ex) {
					ex.printStackTrace();
				}
			}
		} else {
			try {
				var beanInfo = Introspector.getBeanInfo(o.getClass());
				for (PropertyDescriptor pd : beanInfo.getPropertyDescriptors()) {
					if (
							!"class".equals(pd.getName()) 
							&& !"declaringClass".equals(pd.getName())
							&& !"rendered".equals(pd.getName())
							//&& !"empty".equals(pd.getName())
							//&& !"blank".equals(pd.getName())
							) {
					    try {
//					    	if (pd.getReadMethod() != null && pd.getWriteMethod() != null) {
//								System.out.println(pd.getName() + " = " + pd.getReadMethod().invoke(o).toString());
						    	ReflectiveTreeItem child;
						    	if (GTFieldsReflect.class.isAssignableFrom(o.getClass())) {
							    	child = new ReflectiveTreeItem(new PropertyEntry(this, pd, o, ((GTFieldsReflect)o).getFormatter(pd.getName()), ((GTFieldsReflect)o).getParser(pd.getName()), ((GTFieldsReflect)o).getNode()));
						    	} else {
							    	child = new ReflectiveTreeItem(new PropertyEntry(this, pd, o));
						    	}
//								System.out.println("Trying to access "+pd.getName());
//								System.out.println(pd.getReadMethod().invoke(o));
						    	children.add(child);
//					    	}
					    	
						} catch (IllegalArgumentException | NullPointerException 
								//| IllegalAccessException | InvocationTargetException 
								ex) {ex.printStackTrace();}
					}
				}
			} catch (IntrospectionException ex) {ex.printStackTrace();}
		}
			
//		if (children.size() == 0) leaf = true;
        return children;
    }
}