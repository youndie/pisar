// The popover's references, cut from the design's MenuBar_* boards (B-50): the app draws the popover in
// a window of its own, not the board's drawn menu bar, so its fixtures are held against this rectangle.
// The board places the popover at right 150 and top 40 of 1280 x 800, 320 wide; the cut keeps 10 px to
// its left and 8 above, and its shadow. Run from the repository root:
//   java reference/design/CropPopover.java
import java.io.File;
import javax.imageio.ImageIO;

public class CropPopover {
    static final int X = 800, Y = 32, W = 350, H = 290;

    public static void main(String[] args) throws Exception {
        File dir = new File("reference/design/references");
        for (String state : new String[] {"Idle", "Recording", "Processing"}) {
            for (String theme : new String[] {"InkGouacheLight", "InkGouacheNight", "BrightCel"}) {
                var board = ImageIO.read(new File(dir, "MenuBar_" + state + "_" + theme + ".png"));
                var out = new File(dir, "MenuBarPopover_" + state + "_" + theme + ".png");
                ImageIO.write(board.getSubimage(X, Y, W, H), "png", out);
                System.out.println(out);
            }
        }
    }
}
