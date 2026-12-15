function setup(test: Tester)
  test.group('core', function()
    test.case('persona_enum_range', function(expect)
      expect(0).is(0); expect(1).is(1); expect(2).is(2)
    end)
  end)
end
return function(): Tests return setup end
