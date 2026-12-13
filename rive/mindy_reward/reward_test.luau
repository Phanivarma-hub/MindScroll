function setup(test: Tester)
  test.group('reward_tiers', function()
    test.case('tiers_ascending', function(expect)
      local tiers = { 3, 7, 14, 30 }
      for i = 2, #tiers do expect(tiers[i] > tiers[i-1]).is(true) end
    end)
  end)
end
return function(): Tests return setup end
