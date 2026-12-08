package fr.ni240sx.ucgt.shared.reflection;

import java.util.ArrayList;

import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.FormatterMethod;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.GTListReflect;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.ParserMethod;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.ReflectionExpandableList;
import javafx.scene.layout.Region;

public class ReflectiveArrayList<E extends Object> extends ArrayList<E> implements GTListReflect, ReflectionExpandableList<E> {

	private static final long serialVersionUID = 1434549080554034294L;

	public ReflectiveArrayList(FormatterMethod<Object> formatter, ParserMethod<Object> parser, ConstructorCaller<Region> node, ConstructorCaller<E> constructor) {
		super();
		this.formatter = formatter;
		this.parser = parser;
		this.node = node;
		this.constructor = constructor;
	}

	private FormatterMethod<Object> formatter;
	private ParserMethod<Object> parser;
	private ConstructorCaller<Region> node;
	private ConstructorCaller<E> constructor;
	
	@Override
	public FormatterMethod<Object> getFormatter() {
		return formatter;
	}

	@Override
	public ParserMethod<Object> getParser() {
		return parser;
	}

	@Override
	public Region getNode() {
		if (node == null) return null;
		return node.construct();
	}

	@Override
	public E newElementConstructor() {
		if (constructor == null) return null;
		return constructor.construct();
	}

	public static interface ConstructorCaller<t>{
		public abstract t construct();
	}
}