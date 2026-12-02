package main.pojo;
import lombok.AllArgsConstructor;

@AllArgsConstructor
// if we make the particpant class immutable, that will help with thread safety because another thread cant go in and change a name mid call,
// and then we don't even know if that will be properly represented.
public class Participant {
    private String name;
    private String gift;

    public String toString(){
        return this.name;
    }
}
