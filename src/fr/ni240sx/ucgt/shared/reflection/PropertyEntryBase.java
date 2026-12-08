package fr.ni240sx.ucgt.shared.reflection;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Objects;

import fr.ni240sx.ucgt.shared.Hash;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

public abstract class PropertyEntryBase extends HBox{
	public FormatterMethod<Object> formatter;
	public ParserMethod<Object> parser;
	public Object parent;
	public Object o;
	PropertyDescriptor pd; //have both object and property descriptor in parallel

	public ReflectiveTreeItem treeItm; //parent
	
	public Region value;
	public CheckBox render;
	
	@SuppressWarnings("unchecked")
	public boolean updateValue() {
		if (pd != null && pd.getReadMethod() != null)
			try {
				o = pd.getReadMethod().invoke(parent);
			} catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
				e.printStackTrace();
			}
		if (pd != null && pd.getWriteMethod() == null) value.setDisable(true);
		if (o != null && o.getClass() != null) {
			if (formatter != null) {
				//if the reflection is handled properly, won't be the case often but can be used to correct the display
				formatter.format(value, o);
				
//				if (parser == null) ((TextField)value).setDisable(true);

			} else if (o.getClass() == Boolean.class) {
				((CheckBox)value).setSelected((Boolean)o);
				//value.setText("%b".formatted(o));
			} else if (o.getClass().isEnum()) {
				((ComboBox<Object>)value).getSelectionModel().select(o);
			} else if (o.getClass() == Integer.class) {
				((TextField)value).setText(Hash.getVLT((Integer)o, o.toString()));
			} else if (o.getClass() == Short.class) {
				((TextField)value).setText("%d".formatted(o));
			} else if (o.getClass() == Byte.class) {
				((TextField)value).setText("%d".formatted(o));
			} else if (o.getClass() == Float.class) {
				((TextField)value).setText("%f".formatted(o));
			} else if (o.getClass() == String.class) {
				((TextField)value).setText("%s".formatted(o));
			} else if (Integer.TYPE.equals(o.getClass().getComponentType())) {

				((TextField)value).setText("int[%d]".formatted(((int[])o).length));
			} else if (Float.TYPE.equals(o.getClass().getComponentType())) {
				((TextField)value).setText("float[%d]".formatted(((float[])o).length));
			} else if (Object[].class.isAssignableFrom(o.getClass())) {
				((TextField)value).setText("%s[%d]".formatted(o.getClass().getSimpleName(),((Object[])o).length));
				value.setDisable(true);
			
			} else if (List.class.isAssignableFrom(o.getClass())){
				((TextField)value).setText("%s[%d]".formatted(o.getClass().getSimpleName(),((List<?>)o).size()));
//			} else if (ReflectionExpandableList.class.isAssignableFrom(o.getClass())){
//				value.setText("List[%d]".formatted(((ReflectionExpandableList<?>)o).size()));
			} else {
				((TextField)value).setText(o.toString());
				if (!ParserMethod.class.isAssignableFrom(o.getClass())) value.setDisable(true);
				//TODO use an interface here!
//				if (o.getClass() == Matrix4.class) {
////					itm.setValue(itm.getValue() + " =\n" + o.toString());
//					value.setText(o.toString());
//					value.setEditable(false);
//				}
//				if (o.getClass() == Vector3.class) {
////					itm.setValue(itm.getValue() + " = " + o.toString());
//					value.setText(o.toString());
//					value.setEditable(false);
//				}
			}
			return true;
		}
		if (pd != null) {
			((TextField)value).setText("<null>"); //TODO handle creation
			value.setDisable(true);
			return true;
		}
		return false;
	}
	

	@SuppressWarnings("unchecked")
	public boolean updateObject() {
		try {
			if (o != null && o.getClass() != null) {
				if (parser != null) {
					//if the reflection is handled properly, won't be the case often
					o = parser.parse(value);
//					System.out.println("Parsed value "+o);
				} else if (ParserMethod.class.isAssignableFrom(o.getClass())) {
					var p = ((ParserMethod<Object>)o); 
					o = p.parse(value);
				} else if (o.getClass() == Boolean.class) {
					o = ((CheckBox)value).isSelected();
//					o = Boolean.parseBoolean(((TextField)value).getText().strip());
				} else if (o.getClass().isEnum()) {
					o = ((ComboBox<Object>)value).getSelectionModel().getSelectedItem();
				} else if (o.getClass() == Integer.class) {
					try {
						o = Integer.parseInt(((TextField)value).getText().strip());
					} catch (@SuppressWarnings("unused") NumberFormatException e) {
						o = Hash.findVLT(((TextField)value).getText().strip());
					}
				} else if (o.getClass() == Short.class) {
					o = Short.parseShort(((TextField)value).getText().strip());
				} else if (o.getClass() == Byte.class) {
					o = Byte.parseByte(((TextField)value).getText().strip());
				} else if (o.getClass() == Float.class) {
					o = Float.parseFloat(((TextField)value).getText().strip());
				} else if (o.getClass() == String.class) {
					o = ((TextField)value).getText().strip();

				} else if (Integer.TYPE.equals(o.getClass().getComponentType())) {
					var newCount = Integer.parseInt(((TextField)value).getText().substring(((TextField)value).getText().indexOf("[")).replace("[", "").replace("]", "").strip());
					var newarr = new int[newCount];
					System.arraycopy(o, 0, newarr, 0, Math.min(newCount, ((int[])o).length));
					o = newarr;
				} else if (Float.TYPE.equals(o.getClass().getComponentType())) {
					var newCount = Integer.parseInt(((TextField)value).getText().substring(((TextField)value).getText().indexOf("[")).replace("[", "").replace("]", "").strip());
					var newarr = new float[newCount];
					System.arraycopy(o, 0, newarr, 0, Math.min(newCount, ((float[])o).length));
					o = newarr;				

				} else if (List.class.isAssignableFrom(o.getClass())){
					var newCount = Integer.parseInt(((TextField)value).getText().substring(((TextField)value).getText().indexOf("[")).replace("[", "").replace("]", "").strip());
					if (ReflectionExpandableList.class.isAssignableFrom(o.getClass())) {
						var rel = ((ReflectionExpandableList<Object>)o); //generic type erasure gonna be annoying again
						while (newCount < rel.size()) rel.remove(rel.size()-1);
						while (rel.size() < newCount) rel.add(rel.newElementConstructor());
					} else {
						var l = ((List<Object>)o);
						Constructor<? extends Object> constr = null;
						if (l.size() != 0) {
							try {
								constr = l.get(0).getClass().getConstructor();
								if (newCount != 0 || new Alert(AlertType.WARNING, 
										"Removing all elements from this list will prevent you from adding anything back! Continue?", 
										ButtonType.YES, ButtonType.NO)
										.showAndWait()
										.orElse(ButtonType.NO) == ButtonType.YES) {
									while (newCount < l.size()) l.remove(l.size()-1);
									while (l.size() < newCount) l.add(constr.newInstance());
								}
							} catch (Exception e) {
								new Alert(AlertType.ERROR, 
										"Unable to edit the list: no default constructor found!\n"+e.getMessage(), 
										ButtonType.OK).show();
							}
						}
					}
					treeItm.getChildren().clear(); //force refresh
					treeItm.getChildren();
					treeItm.setExpanded(true);
					
				} else {
					//???
					//TODO use an interface here!
	//				if (o.getClass() == Matrix4.class) {
	////					itm.setValue(itm.getValue() + " =\n" + o.toString());
	//					value.setText(o.toString());
	//					value.setEditable(false);
	//				}
	//				if (o.getClass() == Vector3.class) {
	////					itm.setValue(itm.getValue() + " = " + o.toString());
	//					value.setText(o.toString());
	//					value.setEditable(false);
	//				}
					updateValue();
					return false;
				}
				if (pd != null && pd.getWriteMethod() != null) {
					pd.getWriteMethod().invoke(parent, o);
				} 
				updateValue();
				return true;
			}
	
		} catch(Exception e) {
			new Alert(AlertType.ERROR, "Error setting the value: "+e.getMessage(), ButtonType.OK).show();
//			e.printStackTrace();
		}
		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(value);
	}
	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		PropertyEntryBase other = (PropertyEntryBase) obj;
		return Objects.equals(value, other.value);
	}
	
	
	
	public static interface GTSelfReflect{
		
	}
	public static interface GTFieldsReflect{
		public abstract FormatterMethod<Object> getFormatter(String propertyName);
		public abstract ParserMethod<Object> getParser(String propertyName);
		public abstract Region getNode();
	}
	public static interface GTListReflect{
		public abstract FormatterMethod<Object> getFormatter();
		public abstract ParserMethod<Object> getParser();
		public abstract Region getNode();
	}

	public static interface FormatterMethod<t>{
		public abstract void format(Region node, t dat);
	}
	public static interface ParserMethod<t>{
		public abstract t parse(Region node);
	}

	public static interface ReflectionExpandableList<T> extends List<T>{
		public abstract T newElementConstructor();
	}
	
	public static interface Renderable{
		public abstract void setRendered(boolean doRender);
		public abstract boolean getRendered();
	}
}