package app.marsa;

/** Separate task so a share never brings the library in front of the sender. */
public final class Share extends Main {
    @Override void back(){if(tab==3)super.back();else finish();}
}
