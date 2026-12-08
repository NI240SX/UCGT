package fr.ni240sx.ucgt.shared.reflection;

import java.beans.PropertyDescriptor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Objects;

import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;


public class PropertyEntry extends PropertyEntryBase{
	public Label name;
	public PropertyEntry(PropertyDescriptor pd, Object parent) {
		this(null, pd, parent, null, null, null, null, null);
	}
	public PropertyEntry(Object o, String name) {
		this(null, null, null, o, name, null, null, null);
	}
	public PropertyEntry(ReflectiveTreeItem par, PropertyDescriptor pd, Object parent) {
		this(par, pd, parent, null, null, null, null, null);
	}
	public PropertyEntry(ReflectiveTreeItem par, Object o, String name) {
		this(par, null, null, o, name, null, null, null);
	}
	public PropertyEntry(ReflectiveTreeItem par, PropertyDescriptor pd, Object parent, FormatterMethod<Object> formatter, ParserMethod<Object> parser, Region val) {
		this(par, pd, parent, null, null, formatter, parser, val);
	}
	@SuppressWarnings("unchecked")
	public PropertyEntry(ReflectiveTreeItem par, PropertyDescriptor pd, Object parent, Object obj, String n, FormatterMethod<Object> formatter, ParserMethod<Object> parser, Region val){
		super();
		
//		pd.getReadMethod().invoke(o), pd.getName()
		
		this.treeItm = par;
		this.o = obj;
		this.parent = parent;
		this.pd = pd;
		this.formatter = formatter;
		this.parser = parser;
		if (pd != null && pd.getReadMethod() != null) {
			n = pd.getName();
			try {
				obj = pd.getReadMethod().invoke(parent);
			} catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
				e.printStackTrace();
			}
		}
		name = new Label(n);
		
		if (val == null) {
			if (obj != null && obj.getClass() != null) {
				if (obj.getClass() == Boolean.class) {
					val = new CheckBox();
					((CheckBox)val).setSelected((Boolean)obj);
				} else if (obj.getClass().isEnum()) {
					val = new ComboBox<Object>();
					((ComboBox<Object>)val).getItems().addAll(obj.getClass().getEnumConstants());
					((ComboBox<Object>)val).getSelectionModel().select(obj);
				} else {
					val = new TextField(); //default
				}
			} else {
				val = new TextField(); //default
			}
		}
		
		value = val; //= new TextField(); use for formatter/parser constructors
		this.getChildren().addAll(name);
		
		
		if (pd != null && pd.getReadMethod() != null)
			try {
				o = pd.getReadMethod().invoke(parent);
			} catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
				e.printStackTrace();
			}

		if (o != null && Renderable.class.isAssignableFrom(o.getClass())) {
			render = new CheckBox();
			render.setSelected(((Renderable)o).getRendered());
			render.selectedProperty().addListener((obs, was, is) -> ((Renderable)o).setRendered(is));
		}
		
		this.widthProperty().addListener((obs, was, is) -> {
			name.setMaxWidth((Double)is/3.5);
			name.setMinWidth((Double)is/3.5);
			value.setMaxWidth(2*(Double)is/3.5);
			value.setMinWidth(2*(Double)is/3.5);
		});
		

		if (o != null && Renderable.class.isAssignableFrom(o.getClass())) {
			if (updateValue()) this.getChildren().setAll(render,name,value);
		} else {
			if (updateValue()) this.getChildren().setAll(name,value);
		}
		

		if (value.getClass() == TextField.class)
			((TextField)value).setOnAction(evt -> this.updateObject());
		else if (value.getClass().isAssignableFrom(ButtonBase.class))
			((ButtonBase)value).setOnAction(evt -> this.updateObject());
		else if (value.getClass().isAssignableFrom(ComboBox.class))
			((ComboBox<?>)value).setOnAction(evt -> this.updateObject());
		
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, value);
	}
	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		PropertyEntry other = (PropertyEntry) obj;
		return Objects.equals(name, other.name) && Objects.equals(value, other.value);
	}
}


@SuppressWarnings({"rawtypes","unchecked"})
class ListPropertyEntry extends PropertyEntryBase{
	
	public static final StringConverter<Integer> indexConverter = new StringConverter<Integer>() {
        @Override
        public String toString(Integer value) {return "[%d]".formatted(-value);}

        @Override
        public Integer fromString(String string) {
            String valueWithoutUnits = string.replace("[", "").replace("]", "").trim();
            return valueWithoutUnits.isEmpty() ? 0 : -Integer.valueOf(valueWithoutUnits);
        }
    };
	
	public Spinner<Integer> index;
	public List list;
	public boolean firstTime = true;
	public ListPropertyEntry(ReflectiveTreeItem parent, List l, int idx) {
		this(parent, l, idx, null, null, null);
	}
	public ListPropertyEntry(ReflectiveTreeItem parent, List l, int idx, FormatterMethod<Object> formatter, ParserMethod<Object> parser, Region val) {
		this.treeItm = parent;
		this.list = l;
		this.o = l.get(idx);
		index = new Spinner<>(Integer.MIN_VALUE,Integer.MAX_VALUE,0);
		index.getValueFactory().setConverter(indexConverter);
		index.getValueFactory().setValue(-idx);
		index.setEditable(true);
		
		this.formatter = formatter;
		this.parser = parser;
		
		if (val == null) {
			if (o != null && o.getClass() != null) {
				if (o.getClass() == Boolean.class) {
					val = new CheckBox();
					((CheckBox)val).setSelected((Boolean)o);
				} else {
					val = new TextField(); //default
				}
			} else {
				val = new TextField(); //default
			}
		}
		
		value = val; //= new TextField(); use for formatter/parser constructors
		
		this.getChildren().addAll(index);
		

		if (o != null && Renderable.class.isAssignableFrom(o.getClass())) {
			render = new CheckBox();
			render.setSelected(((Renderable)o).getRendered());
			render.selectedProperty().addListener((obs, was, is) -> ((Renderable)o).setRendered(is));
		}

		this.widthProperty().addListener((obs, was, is) -> {
			index.setMaxWidth((Double)is/3.5);
			index.setMinWidth((Double)is/3.5);
			value.setMaxWidth(2*(Double)is/3.5);
			value.setMinWidth(2*(Double)is/3.5);
		});
		
		if (o != null && Renderable.class.isAssignableFrom(o.getClass())) {
			if (updateValue()) this.getChildren().setAll(render,index,value);
		} else {
			if (updateValue()) this.getChildren().setAll(index,value);
		}


		if (value.getClass() == TextField.class)
			((TextField)value).setOnAction(evt -> this.updateObject());
		else if (value.getClass().isAssignableFrom(ButtonBase.class))
			((ButtonBase)value).setOnAction(evt -> this.updateObject());
		else if (value.getClass() == ComboBox.class)
			((ComboBox<?>)value).setOnAction(evt -> this.updateObject());
		
		index.valueProperty().addListener((obs, was, is)->{
			if (idx != -is && 0 <= -is && -is < list.size() && firstTime) {
				firstTime = false; //ugly way to solve an infinite loop
				list.set(idx, list.get(-is));
				list.set(-is, o);
				treeItm.getChildren().clear(); //force refresh
			}
		});
	}
	
	@Override
	public boolean updateObject() {
		var ret = super.updateObject();
		list.set(-index.getValue(), o);
		treeItm.getChildren().clear(); //force refresh
		treeItm.getChildren();
		treeItm.setExpanded(true);
		return ret;
	}
	
}