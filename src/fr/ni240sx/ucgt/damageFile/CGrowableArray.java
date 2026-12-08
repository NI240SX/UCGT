package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;
import java.util.ArrayList;

import fr.ni240sx.ucgt.shared.Utils;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class CGrowableArray<T extends RW> extends ArrayList<T> {
	int m_nMaxSize, m_nSize;
	boolean m_ResizeAllowed;
	ObservableList<T> obs = null;
	public CGrowableArray(ByteBuffer in) {
		super();
		in.getInt(); //m_pData = ??, likely random shit remaining from memory
		m_nSize = in.getInt(); //m_nSize
		this.ensureCapacity(m_nSize);
		m_nMaxSize = in.getInt(); //m_nMaxSize
		m_ResizeAllowed = in.get() != 0; //m_ResizeAllowed = 1
		in.position(in.position()+3); //AAAAAA padding
	}

	public void readPointers(ByteBuffer in) {
		in.position(in.position() + m_nSize*4); //list still unpopulated when at pointer reading stage
	}
	public void read(@SuppressWarnings("unused") ByteBuffer in, ReaderMethod<T> reader) {
		for (int i=0; i<m_nSize; i++)
			this.add(reader.read());
	}
	public void alignRead(ByteBuffer in, ReaderMethod<T> reader) {
		for (int i=0; i<m_nSize; i++) {
			Utils.skipAlignment(in, 0x10);
//			while(in.getInt()==0x0C0C0C0C);
//			in.position(in.position()-4);
			this.add(reader.read());
		}
	}
	
	public ObservableList<T> asObservableList(){
		if (obs == null) obs = FXCollections.observableArrayList(this);
		return obs;
	}
	
	
	private static final long serialVersionUID = -8925597740552416628L;
}
