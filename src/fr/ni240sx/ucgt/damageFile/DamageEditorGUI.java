package fr.ni240sx.ucgt.damageFile;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import fr.ni240sx.ucgt.geometryFile.gui.CustomProgressBar;
import fr.ni240sx.ucgt.shared.BlockType;
import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.OrbitCameraViewport;
import fr.ni240sx.ucgt.shared.Versions;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntry;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase;
import fr.ni240sx.ucgt.shared.reflection.ReflectiveTreeItem;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Stage;
import tech.dashman.dashman.StageSizer;

public class DamageEditorGUI extends Application {
	
	public static boolean debug = false;

	//stuff to put in a config file
	public static String lastDirectoryLoaded = Paths.get("").toAbsolutePath().toString();
	public static String lastFileLoaded = "";
	public static String lastFileSaved = Paths.get("").toAbsolutePath().toString(); //now unused
    public static CheckMenuItem useDarkMode = new CheckMenuItem("Dark mode");
    public static CheckMenuItem disableWarnings = new CheckMenuItem("Disable warning pop-ups");
//	public static boolean widebodyAutoCorrect = true;
	
	public static Group viewportGroup = new Group();
	public static OrbitCameraViewport viewport;

	public static Damage mainDamage = null;
	public static Group bodiesGroup = new Group();
	public static Group planesGroup = new Group();
	public static Group collisionEnvGroup = new Group();
	
    public static StageSizer stageSizer = new StageSizer();
	
    public static TreeView<PropertyEntryBase> partsDisplay = new TreeView<>(); //Searchable
    
//    public static CheckMenuItem displayMarkers = new CheckMenuItem("Display markers");
    public static CheckMenuItem trackpadMode = new CheckMenuItem("Trackpad mode");
    public static CheckMenuItem centerOnPart = new CheckMenuItem("Center camera on selected part");

    public static CheckMenuItem doWireframe = new CheckMenuItem("Wireframe mode");

    public static ArrayList<String> recentFiles = new ArrayList<>();
    public static final int maxRecentFiles = 24;
    public static ArrayList<Stage> openWindows = new ArrayList<>();
    
    public static CustomProgressBar status = new CustomProgressBar();
    
//    public static CheckMenuItem showImportSettingsOnReload = new CheckMenuItem("Show import settings on reload");
    
    public static boolean unsavedChanges = false;
    public static boolean firstBoot = true;
    
	public static void main(String[] args) {
		try {
			readSettings();
		} catch (@SuppressWarnings("unused") Exception e) {
			centerOnPart.setSelected(true);
		}
		
		Hash.addHashes(new File("data/stuff"));
		Hash.addHashes(new File("data/parts"));
		Hash.addHashes(new File("data/mpoints"));
		Hash.addHashes(new File("data/collisionshashes"));

        launch(args);
        
        try {
			writeSettings();
		} catch (IOException e1) {
			e1.printStackTrace();
			System.out.println("Could not save config");
		}
	}

	public static void writeSettings() throws IOException {
		Files.createDirectories(Paths.get(Versions.settingsFolder));
		BufferedWriter bw = new BufferedWriter(new FileWriter(new File(Versions.settingsDmgEd)));
		bw.write("DO NOT MANUALLY EDIT THIS FILE\n" 
				+ lastDirectoryLoaded + "\n" 
				+ lastFileLoaded + "\n" 
				+ lastFileSaved + "\n" 
				+ stageSizer.getHeight() + "\n"
				+ stageSizer.getWidth() + "\n"
				+ stageSizer.getX() + "\n"
				+ stageSizer.getY() + "\n"
				+ stageSizer.getMaximized() + "\n"
				+ Boolean.toString(useDarkMode.isSelected()) + "\n"
				+ Boolean.toString(disableWarnings.isSelected()) + "\n"
				+ Boolean.toString(trackpadMode.isSelected()) + "\n"
				+ Boolean.toString(centerOnPart.isSelected()) + "\n"
				+ Boolean.toString(firstBoot) + "\n");
		for (var f : (recentFiles.size() > maxRecentFiles ? recentFiles.subList(0, maxRecentFiles) : recentFiles)) bw.write(f+">");
		bw.write("\n"
				);		
		bw.close();
	}

	public static void readSettings() throws FileNotFoundException, IOException {
		BufferedReader br = new BufferedReader(new FileReader(new File(Versions.settingsDmgEd)));
		br.readLine(); //="DO NOT MANUALLY EDIT THIS FILE"
		lastDirectoryLoaded = br.readLine();
		lastFileLoaded = br.readLine();
		lastFileSaved = br.readLine();
		stageSizer.setHeight(Double.valueOf(br.readLine()));
		stageSizer.setWidth(Double.valueOf(br.readLine()));
		stageSizer.setX(Double.valueOf(br.readLine()));
		stageSizer.setY(Double.valueOf(br.readLine()));
		stageSizer.setMaximized(Boolean.valueOf(br.readLine()));
		useDarkMode.setSelected( Boolean.valueOf(br.readLine()));
		disableWarnings.setSelected( Boolean.valueOf(br.readLine()));
		trackpadMode.setSelected(Boolean.valueOf(br.readLine()));
		centerOnPart.setSelected(Boolean.valueOf(br.readLine()));
		firstBoot = Boolean.valueOf(br.readLine());
		for (var s : br.readLine().split(">")) if (s != null && !s.isBlank()) recentFiles.add(s);
		//String s;
		//if(!(s=br.readLine()).isBlank())
		br.close();
	}
	
    @Override
	public void start(Stage primaryStage) {
        primaryStage.setTitle(mainDamage == null ? Versions.dmg_Name : Versions.dmg_Name + " - " + mainDamage.m_CarName);

        VBox windowTop = new VBox();
        
        //
        // MENUS BAR
        //
        
        MenuBar menuBar = new MenuBar();
        
        Menu menuFile = new Menu("File");
        MenuItem fileNew = new MenuItem("New");
        MenuItem fileLoad = new MenuItem("Open");
        MenuItem fileReload = new MenuItem("Reload");
        Menu fileLoadRecent = new Menu("Open recent...");
        MenuItem fileSave = new MenuItem("Save as...");
        MenuItem fileExit = new MenuItem("Exit");

        menuFile.getItems().addAll(fileNew, fileLoad, fileReload, fileLoadRecent, fileSave, new SeparatorMenuItem(), fileExit);
        menuFile.setAccelerator(KeyCombination.keyCombination("Alt+F"));

        fileNew.setOnAction(e -> {
    		new Thread(() -> {
				try {
		        	mainDamage = null;
					postLoadUpdate(primaryStage);
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}).start();
        });
        fileNew.setAccelerator(KeyCombination.keyCombination("Ctrl+N"));
        
        fileLoad.setOnAction(handleFileLoad(primaryStage));
        fileLoad.setAccelerator(KeyCombination.keyCombination("Ctrl+O"));
        fileReload.setOnAction(handleFileReload(primaryStage));
        fileReload.setAccelerator(KeyCombination.keyCombination("Ctrl+R"));
        menuFile.setOnShowing(e -> {
        	fileLoadRecent.getItems().clear();
        	for (var f : recentFiles) {
        		var i = new MenuItem(f);
        		i.setOnAction(evt ->{
        	        ButtonType sure = ButtonType.YES;
        	        if (!disableWarnings.isSelected() && unsavedChanges) sure = new Alert(Alert.AlertType.CONFIRMATION, "Are you sure you want to load a new damage model ? Any unsaved changes will be lost.", ButtonType.NO, ButtonType.YES).showAndWait().orElse(ButtonType.NO);
        			if (ButtonType.YES.equals(sure)) {
        				File selected = new File(f);
        				if (selected.isFile()) {
        					try {
        						loadByFileType(primaryStage, selected, true);
        						
        					} catch (Exception ex) {
        						new Alert(Alert.AlertType.ERROR, "Error loading the damage model:\n"+ex.getMessage(), ButtonType.OK).show();
        						ex.printStackTrace();
        			        	System.gc();
        					}
        				}
        	        	System.gc();
        			}

        		});
        		fileLoadRecent.getItems().add(i);
        	}
        });
        fileSave.setOnAction(handleFileSave());
        fileSave.setAccelerator(KeyCombination.keyCombination("Ctrl+S"));
        fileExit.setOnAction(handleFileExit(primaryStage));
        fileExit.setAccelerator(KeyCombination.keyCombination("Alt+F4"));        
        
        
        Menu menuDisplay = new Menu("Display");

        Menu menuRendering = new Menu("Rendering");
        menuRendering.getItems().addAll(doWireframe);
        menuRendering.setAccelerator(KeyCombination.keyCombination("Alt+R"));
        doWireframe.setOnAction(e -> updateWireframe());
        doWireframe.setAccelerator(KeyCombination.keyCombination("Alt+W"));
        
//        Menu menuTools = new Menu("Tools");
//        MenuItem toolCarName = new MenuItem("Change car name...");
//        MenuItem toolPlatform = new MenuItem("Change platform...");

//        menuTools.getItems().addAll(toolCarName);
//        menuTools.setAccelerator(KeyCombination.keyCombination("Alt+T"));
//        toolCarName.setOnAction(handleToolCarName(primaryStage));
//        toolPlatform.setOnAction(handleToolPlatform(primaryStage));
        
        
        
        Menu menuSettings = new Menu("Settings");
        MenuItem settingsAbout = new MenuItem("About " + Versions.dmg_Name + "...");
        MenuItem settingsUpdates = new MenuItem("Check for updates...");
        menuSettings.getItems().addAll(useDarkMode, disableWarnings, trackpadMode, settingsAbout, settingsUpdates);
        menuSettings.setAccelerator(KeyCombination.keyCombination("Alt+S"));

        settingsAbout.setOnAction(e -> showInfoWindow());
        settingsUpdates.setOnAction(e -> {
	    	getHostServices().showDocument("https://github.com/NI240SX/UCGT/releases");
			new Alert(Alert.AlertType.INFORMATION, "Current versions:\n- Geometry Editor v"+Versions.geom_version+" built on "+Versions.geom_build+"\n"
					+ "- DBModelParts Editor v"+Versions.dbmp_Version +"\n- Collisions Editor v"+Versions.collisions_Version, ButtonType.OK).showAndWait();
        });
                
        menuBar.getMenus().addAll(menuFile, menuDisplay, menuRendering, //menuTools, 
        		menuSettings);
//		menuBar.setOnMousePressed(e -> {
//			if (e.isAltDown()) {
//				//kinda debug mode
//		        menuTools.getItems().setAll(toolCarName, toolPlatform, toolCleanLegacy, toolSaving);
//			} else {
//		        menuTools.getItems().setAll(toolCarName, toolPlatform, toolSaving);
//			}
//		});

        
        //
        // SHORTCUTS BAR
        //
        
        
        
        HBox shortcutsBar = new HBox();
        
        Separator infSep = new Separator();
        HBox.setHgrow(infSep, Priority.ALWAYS);
        
//        shortcutsBar.getChildren().addAll();
        
        
        
        
        
        
        
        windowTop.getChildren().addAll(menuBar, shortcutsBar);
        
        viewport = new OrbitCameraViewport(viewportGroup, 0, 0);
        viewportGroup.getChildren().addAll(bodiesGroup, planesGroup, collisionEnvGroup);
        viewport.trackpadMode.bind(trackpadMode.selectedProperty());
        
        
        BorderPane sp = new BorderPane();
        sp.setCenter(viewport);
        sp.setBottom(status);
        
        SplitPane centerPane = new SplitPane();
        centerPane.getItems().addAll(partsDisplay, sp);
        partsDisplay.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
//        partsDisplay.getSelectionModel().selectedItemProperty().addListener(l -> {});
        partsDisplay.setOnKeyPressed(e -> { //.list.
        	if (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.ENTER|| e.getCode() == KeyCode.H) {
        		partsDisplay.getSelectionModel().getSelectedItems().forEach(itm -> {
//        			updateVisibilityRecursive(itm, -1);
        			if (e.isControlDown()) updateVisibilityRecursive(itm, -1);
        			else if (itm.getValue().render != null) {
        				itm.getValue().render .setSelected(!itm.getValue().render.isSelected());
        			}
        		});
        		e.consume();
        	}
        });
        
        BorderPane root = new BorderPane();
        root.setTop(windowTop);
        root.setCenter(centerPane);
        status.progress.setMinHeight(30);
        sp.widthProperty().addListener((obs, o, n) -> status.progress.setMinWidth((double)n));
		status.progress.setProgress(0);
        

        root.setOnKeyPressed(e -> {
        	switch (e.getCode()) {
        	case H:
        		if (e.isAltDown()) partsDisplay.getSelectionModel().getSelectedItems().forEach(itm -> {if (itm.getValue().render != null) itm.getValue().render.setSelected(true);});
        		else partsDisplay.getSelectionModel().getSelectedItems().forEach(itm -> {if (itm.getValue().render != null) itm.getValue().render.setSelected(false);});
        		break;
        	case A:
//        		partsRoot.getChildren().forEach(p -> {
//        			if (p.getValue().display.get()) partsDisplay.getSelectionModel().select(p);
//        		});
        		break;
        	case R:
        		if (e.isAltDown())
        			viewport.resetCamera();
        		break;
        	case NUMPAD5:
        		//reset camera
        		viewport.resetCamera();
        		break;
    		default:
        	}        	
        });
        
		viewport.widthProperty().bind(sp.widthProperty());
		viewport.heightProperty().bind(sp.heightProperty());
		

		updateAllPartsDisplay();
        updateRender();
        
        
        Scene scene = new Scene(root, 1024, 600);
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> {
	        ButtonType sure = ButtonType.YES;
	        if (!disableWarnings.isSelected() && unsavedChanges) sure = new Alert(Alert.AlertType.CONFIRMATION, "Are you sure you want to exit ? Any unsaved changes will be lost.", ButtonType.NO, ButtonType.YES).showAndWait().orElse(ButtonType.NO);
			if (ButtonType.NO.equals(sure)) {
				e.consume();
			} else {
				openWindows.forEach(w -> w.close());
			}
        });

        scene.setOnDragOver(e -> {
        	if (e.getDragboard().hasFiles()) e.acceptTransferModes(TransferMode.ANY);
        	e.consume();
        });
    	scene.setOnDragDropped(e -> {
    		try {
	    		if (e.getDragboard().hasFiles()) {
	    			loadByFileType(primaryStage, e.getDragboard().getFiles().get(0), true);
	    		}
	    		e.consume();
    		} catch (Exception ex) {
    			ex.printStackTrace();
    		}
    	});
    	
        if (useDarkMode.isSelected()) scene.getRoot().setStyle("-fx-base:black");
        useDarkMode.selectedProperty().addListener((obs, wasSelected, isSelected) -> {
            if (isSelected) scene.getRoot().setStyle("-fx-base:black");
            else scene.getRoot().setStyle("");
        });
        stageSizer.setStage(primaryStage);
        
        

        centerPane.setDividerPosition(0, 0.25);
//        centerPane.setDividerPosition(1, 0.75);
    	sp.setMinWidth(0);
    	sp.setMinHeight(0);
        
        scene.widthProperty().addListener((obs, previous, current) -> {    	
            centerPane.setDividerPosition(0, centerPane.getDividerPositions()[0]*((Double)previous/(Double)current));
//            centerPane.setDividerPosition(1, 1+(centerPane.getDividerPositions()[1]-1)*((Double)previous/(Double)current));
        });
//        scene.heightProperty().addListener(c -> {
//        });
        
        primaryStage.show();
        primaryStage.getScene().getRoot().mouseTransparentProperty().bind(primaryStage.focusedProperty().not()); //fix tooltips

		try {
			if (new File(lastDirectoryLoaded + lastFileLoaded).isFile())
				loadByFileType(primaryStage, new File(lastDirectoryLoaded + lastFileLoaded), true);
		} catch (Exception e){
			System.out.println("Error loading the previous file.");
			e.printStackTrace();
		}
		if (firstBoot) {
			showInfoWindow();
			firstBoot = false;
		}
//		TestingFunctions.collisionDisplayTest(viewportGroup);
    }
    
    private static void updateVisibilityRecursive(TreeItem<PropertyEntryBase> itm, int whatVisibility) {
    	if (itm != null) {
			if (itm.getValue().render != null) {
				if (whatVisibility == -1) whatVisibility = itm.getValue().render.isSelected() ? 0 : 1; //invert
				itm.getValue().render .setSelected(whatVisibility == 1);				
			}
			for (var c : itm.getChildren()) updateVisibilityRecursive(c, whatVisibility);
		}
    }
	
	private static void updateWireframe() {
		if (doWireframe.isSelected()) {
//	    	for (var p : parts) p.updateWireframe(true);
		} else {
//	    	for (var p : parts) p.updateWireframe(false);
		}
	}

    public void showInfoWindow() {
    	Stage st = new Stage();
		openWindows.add(st);
		st.setTitle("About " + Versions.dmg_Name);
		
		var v = new VBox();
		
		Label l = new Label("""
				Undercover Geometry Tool is a work-in-progress passion project built during my free time.
				As such, and like any program, it can be prone to all sorts of issues and possible expansions.
				Report them on my Discord or on GitHub.
				
				If you wish to support UCGT and its future developments, consider buying me a coffee.
				Supporters will get early access to Undercover Geometry Tool and the Undercover Exposed mod, a special role and access to a private channel in my Discord server, and their suggestions will be taken in priority. I'm open to commissions as well.
				""");
				
		Label versions = new Label("""
				%s version %s built %s
				needeka %s
				""".formatted(Versions.dmg_Name, Versions.dmg_Version, Versions.geom_build, Versions.year));
		l.setWrapText(true);
		l.setTextAlignment(TextAlignment.JUSTIFY);

		var git = new Hyperlink("UCGT on GitHub");
		git.setOnAction(e -> getHostServices().showDocument("https://github.com/NI240SX/UCGT"));
		var dc = new Hyperlink("Undercover Exposed on Discord");
		dc.setOnAction(e -> getHostServices().showDocument("https://discord.gg/e4gnuWajNm"));
		var kofi = new Hyperlink("Buy me a coffee!");
		kofi.setOnAction(e -> getHostServices().showDocument("https://ko-fi.com/needeka"));
		
		v.getChildren().addAll(l,new Label(), kofi,git,dc, new Label(), versions);
		v.setMaxWidth(500);
		v.setPadding(new Insets(5));
		
		Scene sc = new Scene(v);
		st.setScene(sc);
		if (useDarkMode.isSelected()) sc.getRoot().setStyle("-fx-base:black");
		st.setResizable(false);
		st.setAlwaysOnTop(true);
//		sc.setOnMouseClicked(evt -> {
//			evt.consume();
//			openWindows.remove(st);
//			st.close();
//		});
		st.setOnCloseRequest(e2 -> {
			openWindows.remove(st);
		});
		st.show();
		st.requestFocus();
    }
    
	private static EventHandler<ActionEvent> handleFileLoad(Stage primaryStage) {
		return evt -> {
			
	        ButtonType sure = ButtonType.YES;
	        if (!disableWarnings.isSelected() && unsavedChanges) sure = new Alert(Alert.AlertType.CONFIRMATION, "Are you sure you want to load a new damage model ? Any unsaved changes will be lost.", ButtonType.NO, ButtonType.YES).showAndWait().orElse(ButtonType.NO);
			if (ButtonType.YES.equals(sure)) {

			
				FileChooser fc = new FileChooser();
				fc.setInitialDirectory(new File(lastDirectoryLoaded).isDirectory() ? new File(lastDirectoryLoaded) : new File("."));
				fc.setInitialFileName("AAA_AAA_AAA_01.damage");
				fc.getExtensionFilters().addAll(ALL_LOADING_EXTENSION_FILTERS);
				fc.setTitle("Load any damage model");
				File selected = fc.showOpenDialog(null);
				if (selected != null) {
					try {
						loadByFileType(primaryStage, selected, true);
						
					} catch (Exception e) {
						new Alert(Alert.AlertType.ERROR, "Error loading the damage model:\n"+e.getMessage(), ButtonType.OK).show();
						e.printStackTrace();
			        	System.gc();
					}
				}
	        	System.gc();
			}
        };
	}
	
	public static EventHandler<ActionEvent> handleFileReload(Stage primaryStage) {
		return e -> {

	        ButtonType sure = ButtonType.YES;
	        if (!disableWarnings.isSelected() && unsavedChanges) sure = new Alert(Alert.AlertType.CONFIRMATION, "Are you sure you want to reload the damage model ? Any unsaved changes will be lost.", ButtonType.NO, ButtonType.YES).showAndWait().orElse(ButtonType.NO);
			if (ButtonType.YES.equals(sure)) {

				if (new File(lastDirectoryLoaded+lastFileLoaded).isFile())
				try {
					loadByFileType(primaryStage, new File(lastDirectoryLoaded+lastFileLoaded), true//, showImportSettingsOnReload.isSelected()
							);
					System.gc();
				} catch (Exception e1) {
					e1.printStackTrace();
					new Alert(Alert.AlertType.ERROR, "Error reloading the damage model:\n"+e1.getMessage(), ButtonType.OK).show();
				} else
					if (!disableWarnings.isSelected()) new Alert(Alert.AlertType.WARNING, "Nothing to reload!", ButtonType.OK).show();
			}
        };
	}

	static FileChooser.ExtensionFilter EXT_DAMAGE  = new FileChooser.ExtensionFilter("NFS Undercover Attachment System Memory Image", "*.damage");
	static FileChooser.ExtensionFilter EXT_GLTF = new FileChooser.ExtensionFilter("glTF", "*.gltf");
	static FileChooser.ExtensionFilter EXT_GLx = new FileChooser.ExtensionFilter("glTF", "*.gltf", "*.glb");
	static FileChooser.ExtensionFilter EXT_ALL = new FileChooser.ExtensionFilter("All files", "*.*");
	static FileChooser.ExtensionFilter EXT_SUPPORTED = new FileChooser.ExtensionFilter("All supported files", "*.damage", "*.gltf", "*.glb");
//	static FileChooser.ExtensionFilter EXT_GLB = new FileChooser.ExtensionFilter("glTF Binary", "*.glb"));
	
	static FileChooser.ExtensionFilter[] ALL_LOADING_EXTENSION_FILTERS = {EXT_SUPPORTED,EXT_DAMAGE,EXT_ALL}; //EXT_GLx
	static FileChooser.ExtensionFilter[] ALL_SAVING_EXTENSION_FILTERS = {EXT_DAMAGE}; //EXT_GLTF
	
	public static EventHandler<ActionEvent> handleFileSave() {
		return e -> {
			
			if (mainDamage == null) {
				if (!disableWarnings.isSelected()) new Alert(Alert.AlertType.WARNING, "Nothing to save!", ButtonType.OK).show();
				return;
			}
			
    		FileChooser fc = new FileChooser();
			fc.setInitialDirectory(new File(lastFileSaved).getParentFile().isDirectory() ? new File(lastFileSaved).getParentFile() : new File("."));
//			fc.setInitialFileName(lastFileLoaded.replace(lastFileLoaded.split("\\.")[lastFileLoaded.split("\\.").length-1], "BIN"));
			fc.setInitialFileName(mainDamage.m_CarName);
			fc.getExtensionFilters().addAll(ALL_SAVING_EXTENSION_FILTERS);
			
			fc.selectedExtensionFilterProperty().addListener((obs, was, is) -> {
				if (obs.getValue() != EXT_DAMAGE) fc.setInitialFileName(mainDamage.m_CarName);
				else fc.setInitialFileName(mainDamage.m_CarName);
			});
			fc.setTitle("Save " + mainDamage.m_CarName+ "");
			
			try {
				File f = fc.showSaveDialog(null);
				if (f != null) {
					remindSavingSettingsAndDoSaving(f, fc.getSelectedExtensionFilter());
		    		e.consume();        
				}
			} catch (Exception e1) {
				e1.printStackTrace();
            	new Alert(Alert.AlertType.ERROR, "Error saving model!\n"+e1.getMessage()).show();
			}
        };
	}

	public static void remindSavingSettingsAndDoSaving(File f, ExtensionFilter filter) {
		//running on UI thread till there
		new Thread() {
		    @Override
			public void run() {
		    	
//				final CountDownLatch latch = new CountDownLatch(1);
//				
//				javafx.application.Platform.runLater(() -> {
//					Stage st = new Stage();
//					var vb = new VBox();
////					var show = new CheckBox("Always show this menu");	
//					var ok = new Button("OK");
//					
//				    var textures = new CheckBox("Import and export textures along with geometry");
//				    textures.selectedProperty().bindBidirectional(importExportTextures.selectedProperty());
//				    var selonly = new CheckBox("Export selected parts only");
//				    selonly.selectedProperty().bindBidirectional(exportSelectedOnly.selectedProperty());
//				    
//				    vb.getChildren().addAll(textures, selonly);
//					
//					
//					
//					ok.setCenterShape(true);
//					ok.setDefaultButton(true);
//					
//					vb.getChildren().addAll(ok); //show
//					vb.setAlignment(Pos.CENTER);
//					vb.setPadding(new Insets(5));
//
////					show.selectedProperty().addListener((obs, o, n) -> showImportSettingsOnReload.setSelected(n));
//					
//					
//					openWindows.add(st);
//					st.setTitle("Saving settings");
//					Scene sc = new Scene(vb);
//					if (useDarkMode.isSelected()) sc.getRoot().setStyle("-fx-base:black");
//					st.setScene(sc);
//					st.show();
//					ok.requestFocus();
//
//
//					ok.setOnAction(e -> {
//						latch.countDown();
//						openWindows.remove(st);
//						st.close();
//					});
//					st.setOnCloseRequest(e -> {
//						latch.countDown();
//						openWindows.remove(st);
//					});
//				});
//		    	
//				try {
//					latch.await();
//				} catch (InterruptedException e) {
//					e.printStackTrace();
//				}

				
		    	lastFileSaved = f.getAbsolutePath();
				if (f.isFile()) {
					File f_old = new File(lastFileSaved);
					
//								f_old.renameTo(new File(f_old.getAbsoluteFile() + ".bak_" + DateTimeFormatter.ofPattern("uuMMdd-HHmmss").format(LocalDateTime.ofEpochSecond(f_old.lastModified(), 0, ZoneOffset.UTC))));
					f_old.renameTo(new File(f_old.getAbsolutePath() + ".bak_" + new SimpleDateFormat("yyMMdd-HHmmss").format(new Date(f_old.lastModified()))));
				}
				
				//TODO
//		    	var oldParts = mainDamage.parts;
//		    	if (exportSelectedOnly.isSelected()) {
//		    		mainDamage.parts = new ArrayList<>();
//		    		for (var p : parts) if (p.display.get()){
//		    			mainDamage.parts.add(p.part);
//		    		}
//		    	}
//		    	
//				try {
//					if (filter == EXT_DAMAGE) {
//						mainDamage.save(f, status);
//						if (mainTPK != null && importExportTextures.isSelected() && f.getName().contains("GEOMETRY")) { // && mainGeometry.isImported
////										var fTex = new File(f.getParent()+File.separator+"TEXTURES.BIN");
//							var fTex = new File(f.getCanonicalPath().replace("GEOMETRY", "TEXTURES"));
//							if (fTex.isFile()) {
//								fTex.renameTo(new File(fTex.getAbsolutePath() + ".bak_" + new SimpleDateFormat("yyMMdd-HHmmss").format(new Date(fTex.lastModified()))));
//							}
//							mainTPK.defaultCompressionType = mainDamage.defaultCompressionType;
//							mainTPK.defaultCompressionLevel = mainDamage.defaultCompressionLevel;
//							mainTPK.save(new File(f.getCanonicalPath().replace("GEOMETRY", "TEXTURES")), status);
//						}
//						javafx.application.Platform.runLater(() -> {
//							if (!disableWarnings.isSelected()) new Alert(Alert.AlertType.INFORMATION, "Model saved successfully.", ButtonType.OK).show();
//							status.text.setText(null);
//							status.progress.setProgress(0);
//						});
//						
//					} else if (filter == EXT_OBJ) {
//						javafx.application.Platform.runLater(() -> {
//							status.text.setText("Saving Wavefront OBJ...");
//							status.progress.setProgress(-1);
//						});
//						WavefrontOBJ.save(mainDamage, f.getAbsolutePath());
//						writeConfigAndTextures(f);
//						
//					} else if (filter == EXT_Z3D) {
//						javafx.application.Platform.runLater(() -> {
//							status.text.setText("Saving ZModeler2 scene...");
//							status.progress.setProgress(-1);
//						});
//						ZModelerZ3D.save(mainDamage, f.getAbsolutePath());
//						writeConfigAndTextures(f);
//					} else if (filter == EXT_GLTF) {
//						javafx.application.Platform.runLater(() -> {
//							status.text.setText("Saving glTF...");
//							status.progress.setProgress(-1);
//						});
//						GLTF.save(mainDamage, f.getAbsolutePath(), false);
//						writeConfigAndTextures(f);
//					} 
////								else if (filter == TYPE_GLB) {
////									javafx.application.Platform.runLater(() -> {
////										status.text.setText("Saving glTF Binary...");
////										status.progress.setProgress(-1);
////									});
////									GLTF.save(mainGeometry, f.getAbsolutePath(), true);
////									writeConfigAndTextures(f);
////								}
//				} catch (Exception e2) {
//					e2.printStackTrace();
//					javafx.application.Platform.runLater(() -> new Alert(Alert.AlertType.ERROR, "Error saving model!\n"+e2.getMessage()).show());
//				}
//
//		    	mainDamage.parts = oldParts;
		    }

//			private void writeConfigAndTextures(@SuppressWarnings("hiding") File f) throws IOException, Exception {
//				javafx.application.Platform.runLater(() -> {
//					status.text.setText("Writing configuration file...");
//					status.progress.setProgress(-1);
//				});
//				mainDamage.writeConfig(new File(f.getParent() + File.separator + f.getName().replace(f.getName().split("\\.")[f.getName().split("\\.").length-1], "ini")));
//				if (importExportTextures.isSelected() && loadTextures.isSelected() && mainTPK != null) {
//					javafx.application.Platform.runLater(() -> {
//						status.text.setText("Writing textures...");
//						status.progress.setProgress(-1);
//					});
//					mainTPK.exportToFolder(f.getParent(), mainDamage.carname);
//				}
//				
//				javafx.application.Platform.runLater(() -> {
//					if (!disableWarnings.isSelected()) new Alert(Alert.AlertType.INFORMATION, "Model exported successfully.", ButtonType.OK).show();
//					status.text.setText(null);
//					status.progress.setProgress(0);
//				});
//			}
		}.start();
	}
	
	public static EventHandler<ActionEvent> handleFileExit(Stage primaryStage) {
		return e -> {
	        ButtonType sure = ButtonType.YES;
	        if (!disableWarnings.isSelected() && unsavedChanges)  sure = new Alert(Alert.AlertType.CONFIRMATION, "Are you sure you want to exit ? Any unsaved changes will be lost.", ButtonType.NO, ButtonType.YES).showAndWait().orElse(ButtonType.NO);
			if (ButtonType.YES.equals(sure)) {
				primaryStage.close();
			}
        };
	}
	
	private static void loadByFileType(Stage primaryStage, File selected, @SuppressWarnings("unused") boolean showSetup) throws Exception {
		new Thread() {
			@Override
			public void run() {
				try {
					unsavedChanges = false;
					javafx.application.Platform.runLater(() -> {
						status.text.setText("Loading file...");
						status.progress.setProgress(-1);
					});
					
					//try guess signature
					
					FileInputStream fis = new FileInputStream(selected);
					int signature = getNextInt(fis);
//					int firstBlockLength = getNextInt(fis);
					fis.close();
					
					if (signature == BlockType.Damage.getKey()){
						
						loadDamage(selected);
						lastFileLoaded = selected.getName();
						lastDirectoryLoaded = selected.getAbsolutePath().replace(selected.getName(), "");
						if (recentFiles.contains(selected.getAbsolutePath())) recentFiles.remove(selected.getAbsolutePath());
						recentFiles.add(0, selected.getAbsolutePath());
						postLoadUpdate(primaryStage);
//						if (!disableWarnings.isSelected()) new Alert(Alert.AlertType.INFORMATION, "Model loaded successfully.", ButtonType.OK).show();
						
					}
//					else if (signature == GLTF.glTF_blender || signature == GLTF.glTF_BINARY || selected.getName().toLowerCase(Locale.ROOT).endsWith(".gltf")) {
//						System.out.println("=== glTF IMPORT ===");
//
//						if (!doConfigStuff(selected, showSetup)) return;
//						
//						javafx.application.Platform.runLater(() -> {
//							status.text.setText("Converting glTF...");
//							status.progress.setProgress(-1);
//						});
//
//						GLTF.load(mainDamage, selected);	
//
//						doTPKStuffAndPostLoadUpdate(primaryStage, selected);
//
//					}
				} catch (Error | Exception e) {
					e.printStackTrace();
					javafx.application.Platform.runLater(() -> {
						new Alert(Alert.AlertType.ERROR, "Error loading the model:\n"+e.getMessage(), ButtonType.OK).show();
						status.text.setText(null);
						status.progress.setProgress(0);
					});
				}
			}

//			@SuppressWarnings("hiding")
//			private void doTPKStuffAndPostLoadUpdate(Stage primaryStage, File selected) throws InterruptedException {
//				lastFileLoaded = selected.getName();
//				lastDirectoryLoaded = selected.getAbsolutePath().replace(selected.getName(), "");
//				if (recentFiles.contains(selected.getAbsolutePath())) recentFiles.remove(selected.getAbsolutePath());
//				recentFiles.add(0, selected.getAbsolutePath());
//				
//				postLoadUpdate(primaryStage);
//			}
//
//			@SuppressWarnings("hiding")
//			private boolean doConfigStuff(File selected, boolean showSetup) throws Exception, IOException {
//				var valid = true;
//				javafx.application.Platform.runLater(() -> {
//					status.text.setText("Reading configuration file...");
//					status.progress.setProgress(-1);
//				});
//
////				if (!new File(selected.getParent()+File.separator+selected.getName().replace(selected.getName().split("\\.")[selected.getName().split("\\.").length-1], "ini")).isFile())
////					throw new Exception("Missing configuration file:\n" + selected.getParent()+File.separator+selected.getName().replace(selected.getName().split("\\.")[selected.getName().split("\\.").length-1], "ini"));
////
////				var oldGeom = mainDamage;
////				mainDamage = new Geometry();
////				currentConfig = mainDamage.readConfig(new File(selected.getParent()+File.separator+selected.getName().replace(selected.getName().split("\\.")[selected.getName().split("\\.").length-1], "ini")));
////
////				if (showSetup) valid = showGeometrySettings(new File(selected.getParent()+File.separator+selected.getName().replace(selected.getName().split("\\.")[selected.getName().split("\\.").length-1], "ini")));
//				if (!valid) {
////					mainDamage = oldGeom;
//					javafx.application.Platform.runLater(() -> {
//						status.text.setText(null);
//						status.progress.setProgress(0);
//					});
//				}
//				return valid;
//			}

		}.start();
		
		
	}

	private static int getNextInt(FileInputStream fis) throws IOException {
		return fis.read() | fis.read() << 8 | fis.read() << 16 | fis.read() << 24;
	}
	
	private static void loadDamage(File input) throws Exception {
		FileInputStream fis = new FileInputStream(input);
		byte [] arr = new byte[(int)input.length()];
//		fis.skipNBytes(4); //if this method is called on a file, we assume that the file is a geometry, therefore the first blockid can be skipped
		//don't skip bytes, as the file contents depend on pointers!
		fis.read(arr);
		fis.close();
		loadDamage(arr);
	}
			
	private static void loadDamage(byte[] arr) throws Exception {
		javafx.application.Platform.runLater(() -> {
			status.text.setText("Loading damage...");
			status.progress.setProgress(-1);
		});
		var bb = ByteBuffer.wrap(arr);
		bb.getInt();
		mainDamage = new Damage(bb);
	}


	private static void postLoadUpdate(Stage primaryStage) {
		javafx.application.Platform.runLater(() -> {
			primaryStage.setTitle(mainDamage == null ? Versions.dmg_Name : Versions.dmg_Name + " - " + mainDamage.m_CarName);
			//partsDisplay.filter.setText("");
		});
		
//		try {
//			partsDisplay.setRoot(mainDamage == null ? null : new ReflectiveTreeItem(new PropertyEntry(mainDamage, mainDamage.m_CarName)));
//		} catch (Exception e) {
//			//exception happens but still works and speeds up loading lol
//		}
		
		//partsDisplay.updateTreeView();

		javafx.application.Platform.runLater(() -> {
			partsDisplay.setRoot(mainDamage == null ? null : new ReflectiveTreeItem(new PropertyEntry(mainDamage, mainDamage.m_CarName)));
			bodiesGroup.getChildren().clear();
			planesGroup.getChildren().clear();
			collisionEnvGroup.getChildren().clear();
			updateAllPartsDisplay();
			status.text.setText(null);
			status.progress.setProgress(0);
		});

	}
    
	private static void updateRender() {
//    	viewport.viewportGroup.getChildren().clear();
    	
//    	for (var p : parts) if (p.isOpaque()) p.updateRender();
//    	for (var p : parts) if (p.hasTransparency()) p.updateRender();
    	System.gc();
    	
    }
        
    private static void updateAllPartsDisplay() { //updates visual parts but shouldn't
    	//TODO?
    }
}